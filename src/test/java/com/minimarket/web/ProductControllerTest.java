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

import com.minimarket.config.JwtConfig;
import com.minimarket.config.SecurityConfig;
import com.minimarket.dto.ProductResponse;
import com.minimarket.entity.ProductType;
import com.minimarket.exception.ErrorMessageResolver;
import com.minimarket.exception.ProblemDetailSecurityHandler;
import com.minimarket.service.ProductService;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ProductController.class)
@ActiveProfiles("test")
@Import({ErrorMessageResolver.class, JwtConfig.class, ProblemDetailSecurityHandler.class,
        SecurityConfig.class})
@WithMockUser(roles = "ADMIN")
class ProductControllerTest {

    private static final ProductResponse NOODLES = new ProductResponse(4L, "TP090", "Mì Hảo Hảo",
            ProductType.FOOD, 100, new BigDecimal("4500"), new BigDecimal("0.05"), 1L,
            null, null, null, null, null, null, null, 0L);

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
    void etagChangesWhenVatRateChanges() throws Exception {
        given(productService.findById(4L)).willReturn(NOODLES);
        String etag = mvc.perform(get("/api/products/4")).andReturn().getResponse().getHeader("ETag");
        ProductResponse newVat = new ProductResponse(4L, "TP090", "Mì Hảo Hảo", ProductType.FOOD, 100,
                new BigDecimal("4500"), new BigDecimal("0.08"), 1L, null, null, null, null, null, null, null, 0L);
        given(productService.findById(4L)).willReturn(newVat);

        mvc.perform(get("/api/products/4").header("If-None-Match", etag))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vatRate").value(0.08));
    }

    @Test
    void createReturns201WithLocation() throws Exception {
        given(productService.create(any())).willReturn(NOODLES);

        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content("""
                {"code":"TP090","name":"Mì Hảo Hảo","type":"FOOD","quantity":100,"price":4500,"categoryId":1,
                 "expDate":"2027-03-01"}"""))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/products/4")))
                .andExpect(jsonPath("$.code").value("TP090"));
    }

    @Test
    void deleteReturns204() throws Exception {
        mvc.perform(delete("/api/products/4"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        then(productService).should().delete(4L);
    }
}
