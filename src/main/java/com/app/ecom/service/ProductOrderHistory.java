package com.app.ecom.service;

/** Whether a product appears in any order. Implemented by the orders module. */
public interface ProductOrderHistory {

    boolean hasBeenOrdered(String productId);
}
