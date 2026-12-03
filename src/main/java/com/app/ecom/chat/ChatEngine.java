package com.app.ecom.chat;

import com.app.ecom.chat.ChatDtos.*;
import com.app.ecom.entity.Appointment;
import com.app.ecom.entity.Order;
import com.app.ecom.entity.Product;
import com.app.ecom.entity.ServiceType;
import com.app.ecom.entity.User;
import com.app.ecom.enums.*;
import com.app.ecom.repository.AppointmentRepository;
import com.app.ecom.repository.OrderRepository;
import com.app.ecom.repository.ProductRepository;
import com.app.ecom.repository.ServiceTypeRepository;
import com.app.ecom.service.ServiceBookingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Rule-based assistant with controlled tools: catalogue search and the signed-in user's own
 * orders and appointments. Same behaviour as the storefront's mock engine. Anything it
 * doesn't understand can be handed to an LLM by {@link ChatService}.
 */
@Component
@RequiredArgsConstructor
public class ChatEngine {

    public static final List<String> DEFAULT_SUGGESTIONS =
        List.of("Chargers under ₹20,000", "Where is my order?", "Book a part fitting", "What’s your return policy?");

    private static final Pattern BUDGET = Pattern.compile(
        "(?:under|below|less than|upto|up to|within|max(?:imum)?|budget(?: of| is)?)\\s*(?:rs\\.?|inr|₹)?\\s*([\\d.,]+)\\s*(lakhs?|lacs?|l|k|thousand|cr|crores?)?\\b",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern ORDER_ID = Pattern.compile("\\bORD-\\d{4,6}\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern ESCALATION = Pattern.compile(
        "\\b(human|person|agent|someone|representative|support|complain(t)?|call me|speak to)\\b", Pattern.CASE_INSENSITIVE);

    private static final Map<ProductCategory, String> CATEGORY_LABELS = Map.of(
        ProductCategory.ACCESSORIES, "accessories",
        ProductCategory.BATTERIES, "batteries",
        ProductCategory.CHARGERS, "chargers",
        ProductCategory.CHARGING_STATIONS, "charging stations",
        ProductCategory.SPARE_PARTS, "spare parts");

    private static final Map<FulfillmentStatus, String> FULFILLMENT = Map.of(
        FulfillmentStatus.PLACED, "order placed", FulfillmentStatus.PROCESSING, "processing",
        FulfillmentStatus.READY_FOR_DELIVERY, "ready for delivery", FulfillmentStatus.OUT_FOR_DELIVERY, "out for delivery",
        FulfillmentStatus.DELIVERED, "delivered", FulfillmentStatus.CANCELLED, "cancelled");
    private static final Map<PaymentStatus, String> PAYMENT = Map.of(
        PaymentStatus.PENDING, "payment pending", PaymentStatus.PAID, "paid",
        PaymentStatus.FAILED, "payment failed", PaymentStatus.REFUNDED, "refunded");

    private record Faq(List<Pattern> match, Reply reply) {
    }

    private static Pattern p(String regex) {
        return Pattern.compile(regex);
    }

    private static final List<Faq> FAQS = List.of(
        new Faq(List.of(p("\\b(fitting|fitted|install(ation|ed)?)\\b")), new Reply(
            "Yes — we fit any part at our service centres, whether you bought it from us or not. Charger installation is available for cars. Book a slot online and bring the part with you.",
            List.of(LinksBlock.of("Book a fitting", "/service/book")), null)),
        new Faq(List.of(p("compatib|will it fit|does it fit|\\bfits?\\b")), new Reply(
            "Each product page has a “Fits” line with compatibility notes. If you’re unsure, share your EV’s make, model and year with a person on our team and they’ll confirm before you order.",
            null, List.of("Talk to a person"))),
        new Faq(List.of(p("warranty|guarantee")), Reply.of(
            "Warranty depends on the part — from 6 months on small accessories up to 5 years on battery packs. Each product page lists its warranty. Consumables like filters and cleaning kits aren’t covered.")),
        new Faq(List.of(p("deliver(y|ed)?\\s*(time|take|when|long)|how long.*deliver|when.*(arrive|deliver)|shipping")), Reply.of(
            "In-stock parts ship within 1–2 working days and usually arrive in 3–5 days. Shipping is ₹149, and free on orders of ₹5,000 or more. Pre-order items show their expected dispatch date.")),
        new Faq(List.of(p("\\b(emi|loan|financ|instal?ments?)\\b")), new Reply(
            "Online checkout currently accepts cards, UPI and net banking. EMI isn’t available online yet — a person on our team can help with larger orders like charging stations.",
            null, List.of("Talk to a person"))),
        new Faq(List.of(p("\\bpay(ment)?s?\\b|upi|credit card|net ?banking")), Reply.of(
            "You can pay with credit or debit cards, UPI, or net banking. Your order is confirmed as soon as payment succeeds.")),
        new Faq(List.of(p("cancel+(ation)?.*order|refund|return")), new Reply(
            "Unused parts in their original packaging can be returned within 7 days of delivery for a full refund. You can cancel an order before it ships. Please contact us to start a return — a person will process it.",
            null, List.of("Talk to a person", "Where is my order?"))),
        new Faq(List.of(p("gst|tax|invoice")), Reply.of(
            "Prices are shown before tax; 18% GST is added at checkout and shown on your GST invoice."))
    );

    /** Store policies, for the LLM fallback's system prompt. */
    public static String policyText() {
        StringBuilder sb = new StringBuilder();
        FAQS.forEach(f -> sb.append("- ").append(f.reply().text()).append('\n'));
        return sb.toString();
    }

    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final AppointmentRepository appointmentRepository;
    private final ServiceTypeRepository serviceTypeRepository;

    public record Result(Reply reply, boolean understood) {
    }

    public static boolean isEscalationRequest(String text) {
        return ESCALATION.matcher(text).find();
    }

    public static Reply greeting(User user) {
        return new Reply("Hi" + firstName(user) + "! I’m the VoltDrive assistant. I can help you find EV parts, answer fitting, warranty and return questions"
            + (user != null ? ", check your orders and appointments," : "") + " or book a fitting.", null, DEFAULT_SUGGESTIONS);
    }

    @Transactional(readOnly = true)
    public Result respond(String rawText, User user, int misses) {
        String text = rawText.toLowerCase(Locale.ROOT).trim();

        if (text.matches("^(hi|hello|hey|namaste|good (morning|afternoon|evening))\\b.*") && text.length() < 30) {
            return understood(new Reply("Hi" + firstName(user)
                + "! I can help you find parts, check an order or book a fitting. What would you like to do?", null, DEFAULT_SUGGESTIONS));
        }

        Matcher orderMatch = ORDER_ID.matcher(rawText);
        String orderId = orderMatch.find() ? orderMatch.group().toUpperCase(Locale.ROOT) : null;
        boolean policyQuestion = has(text, "cancel|refund|return");
        if (orderId != null || (!policyQuestion && has(text, "\\b(my )?orders?\\b", "where is my", "track"))) {
            return understood(user == null ? signIn("your orders") : orders(user, orderId));
        }

        if (has(text, "my (appointment|booking|service)s?", "\\bappointments?\\b")) {
            return understood(user == null ? signIn("your appointments") : appointments(user));
        }

        if (has(text, "book.*(service|appointment|fitting)", "\\bservic(e|ing)\\b", "maintenance|repair")) {
            return understood(booking(user));
        }

        List<Product> products = productRepository.findAll().stream().filter(pr -> pr.getStatus() == ProductStatus.PUBLISHED).toList();
        Optional<Product> product = products.stream()
            .filter(pr -> text.contains(pr.getName().toLowerCase(Locale.ROOT)) || text.contains(pr.getSku().toLowerCase(Locale.ROOT)))
            .findFirst();
        if (product.isPresent()) {
            Product pr = product.get();
            ProductAvailability a = pr.effectiveAvailability();
            String stock = a == ProductAvailability.IN_STOCK ? "In stock" : a == ProductAvailability.PRE_ORDER ? "Available to pre-order" : "Out of stock";
            return understood(new Reply(pr.getName() + " (" + pr.getBrand() + "): " + pr.getShortDescription()
                + "\n• " + Money.inr(pr.getPrice()) + "\n• Fits: " + pr.getCompatibility() + "\n• " + stock,
                List.of(productBlock(List.of(pr))), List.of("Will it fit my EV?", "Book a part fitting")));
        }

        ProductCategory category = parseCategory(text);
        BigDecimal budget = parseBudget(text);
        boolean wantsCheap = has(text, "cheapest|affordable|budget");
        if (category != null || budget != null || has(text, "recommend|suggest|looking for|need an?|show me|offers?|deals?")) {
            return understood(discovery(products, text, category, budget, wantsCheap));
        }

        for (Faq faq : FAQS) {
            if (faq.match().stream().anyMatch(m -> m.matcher(text).find())) {
                return understood(faq.reply());
            }
        }

        if (has(text, "\\b(thanks|thank you|thx|great|perfect)\\b")) {
            return understood(new Reply("You’re welcome! Anything else I can help with?", null, DEFAULT_SUGGESTIONS));
        }

        return new Result(fallback(misses), false);
    }

    public static Reply fallback(int misses) {
        if (misses >= 1) {
            List<String> s = new ArrayList<>(List.of("Talk to a person"));
            s.addAll(DEFAULT_SUGGESTIONS.subList(0, 2));
            return new Reply("Sorry, I’m still not sure how to help with that. Would you like to talk to a person?", null, s);
        }
        return new Reply("Sorry, I didn’t quite get that. I can help with parts, orders, returns and fitting appointments.", null, DEFAULT_SUGGESTIONS);
    }

    private Reply orders(User user, String orderId) {
        List<Order> recent = orderRepository.findTop5ByUserIdOrderByCreatedAtDesc(user.getId());
        List<Order> picked;
        if (orderId != null) {
            picked = orderRepository.findById(orderId).filter(o -> o.getUser().getId().equals(user.getId())).map(List::of).orElse(List.of());
            if (picked.isEmpty()) {
                return new Reply("I couldn’t find order " + orderId + " on your account. Check the number, or see all your orders.",
                    List.of(LinksBlock.of("My orders", "/account/orders")), null);
            }
        } else {
            picked = recent.subList(0, Math.min(3, recent.size()));
        }
        if (picked.isEmpty()) {
            return new Reply("You don’t have any orders yet.", List.of(LinksBlock.of("Browse products", "/products")), null);
        }
        Order first = picked.get(0);
        String text = orderId != null
            ? "Order " + first.getId() + " is " + FULFILLMENT.get(first.getFulfillmentStatus()) + " (" + PAYMENT.get(first.getPaymentStatus()) + ")."
            : picked.size() == 1 ? "Here is your latest order:" : "Here are your " + picked.size() + " most recent orders:";
        List<OrderItem> items = picked.stream().map(o -> new OrderItem(o.getId(), o.getCreatedAt(),
            o.getLines().get(0).getProductName() + (o.getLines().size() > 1 ? " + " + (o.getLines().size() - 1) + " more" : ""),
            o.getPaymentStatus().value(), o.getFulfillmentStatus().value())).toList();
        return new Reply(text, List.of(new OrdersBlock(items)), null);
    }

    private Reply appointments(User user) {
        Instant now = Instant.now();
        List<Appointment> upcoming = appointmentRepository.findByUserOrderByStartAtDesc(user).stream()
            .filter(a -> (a.getStatus() == AppointmentStatus.BOOKED || a.getStatus() == AppointmentStatus.CONFIRMED) && a.getStartAt().isAfter(now))
            .sorted(Comparator.comparing(Appointment::getStartAt))
            .toList();
        if (upcoming.isEmpty()) {
            return new Reply("You have no upcoming service appointments.", List.of(LinksBlock.of("Book a service", "/service/book")),
                List.of("Book a service"));
        }
        List<AppointmentItem> items = upcoming.stream().map(a -> new AppointmentItem(String.valueOf(a.getId()), a.getReference(),
            a.getStartAt(), a.getServiceType().getName(), a.getCenter().getCity(), a.getStatus().value())).toList();
        return new Reply("You have " + upcoming.size() + " upcoming appointment" + (upcoming.size() > 1 ? "s" : "")
            + ". You can reschedule or cancel up to " + ServiceBookingService.CHANGE_CUTOFF.toHours() + " hours before.",
            List.of(new AppointmentsBlock(items), LinksBlock.of("Manage appointments", "/account/appointments")), null);
    }

    private Reply booking(User user) {
        StringBuilder list = new StringBuilder();
        for (ServiceType t : serviceTypeRepository.findAllByOrderByPositionAsc()) {
            int m = t.getDurationMinutes();
            String duration = m < 60 ? m + " min" : (m / 60) + " hr";
            String price = t.getPriceFrom().signum() > 0 ? "from " + Money.inr(t.getPriceFrom()) : "free";
            list.append("• ").append(t.getName()).append(" (about ").append(duration).append(", ").append(price).append(")\n");
        }
        return new Reply("You can book online at any of our service centres. We offer:\n" + list
            + "Pick a centre, date and time — you’ll see live availability.",
            List.of(LinksBlock.of("Book a service", "/service/book")), user != null ? List.of("My appointments") : null);
    }

    private Reply discovery(List<Product> products, String text, ProductCategory category, BigDecimal budget, boolean wantsCheap) {
        boolean onSale = has(text, "offers?|deals?|discount|sale");
        Comparator<Product> order = wantsCheap
            ? Comparator.comparing(Product::getPrice)
            : Comparator.comparingLong(Product::getUnitsSold).reversed();
        List<Product> list = products.stream()
            .filter(pr -> category == null || pr.getCategory() == category)
            .filter(pr -> budget == null || pr.getPrice().compareTo(budget) <= 0)
            .filter(pr -> !onSale || pr.effectiveCompareAtPrice() != null)
            .filter(pr -> pr.effectiveAvailability() != ProductAvailability.OUT_OF_STOCK)
            .sorted(order)
            .toList();

        List<String> params = new ArrayList<>();
        if (category != null) {
            params.add("category=" + category.value());
        }
        if (onSale) {
            params.add("onSale=true");
        }
        if (wantsCheap) {
            params.add("sort=price_asc");
        }
        String link = "/products" + (params.isEmpty() ? "" : "?" + String.join("&", params));
        String what = (category != null ? CATEGORY_LABELS.get(category) : onSale ? "offers" : "products")
            + (budget != null ? " under " + Money.inr(budget) : "");

        if (list.isEmpty()) {
            return new Reply("I couldn’t find " + what + " right now. Try a higher budget or another category.",
                List.of(LinksBlock.of("Browse all products", "/products")), null);
        }
        return new Reply(wantsCheap ? "The most affordable " + what + ":" : "Popular " + what + ":",
            List.of(productBlock(list.subList(0, Math.min(3, list.size()))),
                LinksBlock.of("See all " + list.size() + " matches", link)), null);
    }

    static BigDecimal parseBudget(String text) {
        Matcher m = BUDGET.matcher(text);
        if (!m.find()) {
            return null;
        }
        BigDecimal value;
        try {
            value = new BigDecimal(m.group(1).replace(",", ""));
        } catch (NumberFormatException e) {
            return null;
        }
        String unit = m.group(2) == null ? "" : m.group(2).toLowerCase(Locale.ROOT);
        if (unit.startsWith("l")) {
            return value.multiply(BigDecimal.valueOf(100_000));
        }
        if (unit.equals("k") || unit.equals("thousand")) {
            return value.multiply(BigDecimal.valueOf(1_000));
        }
        if (unit.startsWith("cr")) {
            return value.multiply(BigDecimal.valueOf(10_000_000));
        }
        return value;
    }

    static ProductCategory parseCategory(String text) {
        if (has(text, "charging stations?|\\bstations?\\b|dc fast")) {
            return ProductCategory.CHARGING_STATIONS;
        }
        if (has(text, "\\bchargers?\\b|wallbox|\\bcables?\\b|adapters?")) {
            return ProductCategory.CHARGERS;
        }
        if (has(text, "\\bbatter(y|ies)\\b|battery packs?|\\bcells?\\b")) {
            return ProductCategory.BATTERIES;
        }
        if (has(text, "spare|\\bparts?\\b|brake|tyres?|tires?|wipers?|controllers?|filters?")) {
            return ProductCategory.SPARE_PARTS;
        }
        if (has(text, "accessor|helmets?|covers?|mats?|mounts?|locks?")) {
            return ProductCategory.ACCESSORIES;
        }
        return null;
    }

    private static ProductsBlock productBlock(List<Product> list) {
        return new ProductsBlock(list.stream().map(pr -> new ProductItem(pr.getId(), pr.getName(), pr.getBrand(), pr.getIcon(),
            pr.getTint(), pr.getImageUrl(), pr.getPrice(), pr.getCurrency())).toList());
    }

    private static Reply signIn(String what) {
        return new Reply("Please sign in so I can look up " + what + ". I only share account details with the account holder.",
            List.of(LinksBlock.of("Sign in", "/login")), null);
    }

    private static Result understood(Reply reply) {
        return new Result(reply, true);
    }

    private static String firstName(User user) {
        return user == null ? "" : " " + user.getName().split(" ")[0];
    }

    private static boolean has(String text, String... patterns) {
        for (String regex : patterns) {
            if (Pattern.compile(regex).matcher(text).find()) {
                return true;
            }
        }
        return false;
    }

}
