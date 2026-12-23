package com.minimarket.web;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minimarket.dto.ProductResponse;
import com.minimarket.entity.ProductType;
import com.minimarket.exception.ErrorMessageResolver;
import com.minimarket.exception.NotFoundException;
import com.minimarket.service.ProductService;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ProductController.class)
@Import(ErrorMessageResolver.class)
class ProductControllerTest {

    private static final ProductResponse NOODLES = new ProductResponse(4L, "TP090", "Mì Hảo Hảo",
            ProductType.FOOD, 100, new BigDecimal("4500"), new BigDecimal("0.05"), 1L, 0L);

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ProductService productService;

    @Test
    void getReturns200() throws Exception {
        given(productService.findById(4L)).willReturn(NOODLES);

        mvc.perform(get("/api/products/4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("TP090"))
                .andExpect(jsonPath("$.vatRate").value(0.05));
    }

    @Test
    void getUnknownIdReturns404() throws Exception {
        given(productService.findById(999L)).willThrow(new NotFoundException("product.not-found", "999"));

        mvc.perform(get("/api/products/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Không tìm thấy sản phẩm 999"));
    }

    @Test
    void createReturns201WithLocation() throws Exception {
        given(productService.create(any())).willReturn(NOODLES);

        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(body(100)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/products/4")))
                .andExpect(jsonPath("$.code").value("TP090"));
    }

    @Test
    void negativeQuantityReturns400() throws Exception {
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(body(-1)))
                .andExpect(status().isBadRequest());

        then(productService).shouldHaveNoInteractions();
    }

    @Test
    void deleteReturns204() throws Exception {
        mvc.perform(delete("/api/products/4"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        then(productService).should().delete(4L);
    }

    private static String body(int quantity) {
        return """
                {"code":"TP090","name":"Mì Hảo Hảo","type":"FOOD","quantity":%d,"price":4500,"categoryId":1}"""
                .formatted(quantity);
    }
}
