package com.app.ecom;

import com.app.ecom.enums.Role;
import com.app.ecom.storage.ImageStore;
import com.app.ecom.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.matches;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProductImageUploadApiTest extends IntegrationTest {

    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};

    @MockitoBean
    ImageStore imageStore;

    MockMultipartHttpServletRequestBuilder upload(MockMultipartFile file, String token) {
        return (MockMultipartHttpServletRequestBuilder) multipart("/api/admin/products/images").file(file)
            .header("Authorization", "Bearer " + token);
    }

    @Test
    void adminUploadGetsAUrlAndTheTypeComesFromTheBytes() throws Exception {
        when(imageStore.put(any(), any(), any())).thenAnswer(i -> "https://cdn.test/" + i.getArgument(0));
        // Named .jpg and sent as text/plain, but the bytes are a PNG.
        var file = new MockMultipartFile("file", "photo.jpg", "text/plain", PNG);

        mvc.perform(upload(file, tokenFor(Role.ADMIN)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.url").value(startsWith("https://cdn.test/products/")));

        verify(imageStore).put(matches("products/[0-9a-f-]{36}\\.png"), eq("image/png"), eq(PNG));
    }

    @Test
    void notAnImageIsRejected() throws Exception {
        var file = new MockMultipartFile("file", "evil.png", "image/png", "<script>alert(1)</script>".getBytes());
        mvc.perform(upload(file, tokenFor(Role.ADMIN)))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(imageStore);
    }

    @Test
    void customersCantUpload() throws Exception {
        var file = new MockMultipartFile("file", "a.png", "image/png", PNG);
        mvc.perform(upload(file, tokenFor(Role.USER)))
            .andExpect(status().isForbidden());
        verifyNoInteractions(imageStore);
    }
}
