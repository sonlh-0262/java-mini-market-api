package com.minimarket.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minimarket.dto.ProductResponse;
import com.minimarket.entity.ProductType;
import com.minimarket.exception.ErrorMessageResolver;
import com.minimarket.exception.ProductNotFoundException;
import com.minimarket.service.ProductService;
import java.math.BigDecimal;
import java.sql.SQLException;
import org.hibernate.exception.ConstraintViolationException;
import org.hibernate.exception.ConstraintViolationException.ConstraintKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;

@WebMvcTest(ProductController.class)
@ActiveProfiles("test")
@Import({ErrorMessageResolver.class, ProductControllerTest.PageController.class})
@ExtendWith(OutputCaptureExtension.class)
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
    void getUnknownIdReturns404() throws Exception {
        given(productService.findById(999L)).willThrow(new ProductNotFoundException(999L));

        mvc.perform(get("/api/products/999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Product Not Found"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Không tìm thấy hàng có id = 999"))
                .andExpect(jsonPath("$.instance").value("/api/products/999"));
    }

    @Test
    void unexpectedErrorReturns500ProblemAndLogsStackTrace(CapturedOutput output) throws Exception {
        given(productService.findById(4L)).willThrow(new IllegalStateException("secret"));

        expectServerError(mvc.perform(get("/api/products/4")));

        assertThat(output).contains("ERROR", "java.lang.IllegalStateException: secret", "at com.minimarket");
    }

    @Test
    void viewControllerErrorIsNotTurnedIntoProblem() {
        assertThatThrownBy(() -> mvc.perform(get("/page"))).hasRootCauseInstanceOf(IllegalStateException.class);
    }

    @Test
    void serverSideWriteFailureReturns500AndLogsCause(CapturedOutput output) throws Exception {
        given(productService.create(any())).willThrow(writeFailure(ConstraintKind.NOT_NULL, "Column 'name' cannot be null"));

        expectServerError(mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(body(1))));

        assertThat(output).contains("ERROR", "Column 'name' cannot be null", "at com.minimarket");
    }

    @Test
    void uniqueWriteFailureReturns409WithoutLoggingValue(CapturedOutput output) throws Exception {
        given(productService.create(any())).willThrow(writeFailure(ConstraintKind.UNIQUE, "Duplicate entry 'TP090'"));

        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(body(1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Dữ liệu bị trùng hoặc đã thay đổi, vui lòng thử lại"));

        assertThat(output).contains("WARN").doesNotContain("Duplicate entry");
    }

    @Test
    void optimisticLockFailureReturns409() throws Exception {
        given(productService.create(any())).willThrow(new OptimisticLockingFailureException("stale"));

        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(body(1)))
                .andExpect(status().isConflict());
    }

    @Test
    void createReturns201WithLocation() throws Exception {
        given(productService.create(any())).willReturn(NOODLES);

        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(body(100)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/products/4")))
                .andExpect(jsonPath("$.code").value("TP090"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "\"TP090\"      | \" \"",
            "\"Mì Hảo Hảo\" | \"\"",
            "\"FOOD\"       | \"TOY\"",
            "\"FOOD\"       | null",
            "100            | -1",
            "4500           | 0",
            "4500           | -1"
    })
    void invalidRequestDoesNotReachService(String valid, String invalid) throws Exception {
        String body = body(100).replace(valid, invalid);
        assertThat(body).isNotEqualTo(body(100));

        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/products/4").header("If-Match", "\"0-0.05\"")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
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

    private static DataIntegrityViolationException writeFailure(ConstraintKind kind, String message) {
        SQLException cause = new SQLException(message);
        return new DataIntegrityViolationException(message,
                new ConstraintViolationException(message, cause, kind, null));
    }

    private static void expectServerError(ResultActions result) throws Exception {
        result.andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Hệ thống gặp lỗi, vui lòng thử lại sau"));
    }

    private static String body(int quantity) {
        return """
                {"code":"TP090","name":"Mì Hảo Hảo","type":"FOOD","quantity":%d,"price":4500,"categoryId":1}"""
                .formatted(quantity);
    }

    @Controller
    static class PageController {

        @GetMapping("/page")
        String page() {
            throw new IllegalStateException("page");
        }
    }
}
