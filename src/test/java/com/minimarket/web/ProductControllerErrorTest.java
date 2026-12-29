package com.minimarket.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minimarket.config.JwtConfig;
import com.minimarket.config.SecurityConfig;
import com.minimarket.exception.ErrorMessageResolver;
import com.minimarket.exception.ProblemDetailSecurityHandler;
import com.minimarket.exception.ProductNotFoundException;
import com.minimarket.service.ProductService;
import java.sql.SQLException;
import java.util.List;
import org.hibernate.exception.ConstraintViolationException;
import org.hibernate.exception.ConstraintViolationException.ConstraintKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotWritableException;
import org.springframework.stereotype.Controller;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;

@WebMvcTest(ProductController.class)
@ActiveProfiles("test")
@Import({ErrorMessageResolver.class, JwtConfig.class, ProblemDetailSecurityHandler.class,
        SecurityConfig.class,
        ProductControllerErrorTest.PageController.class})
@ExtendWith(OutputCaptureExtension.class)
@WithMockUser(roles = "ADMIN")
class ProductControllerErrorTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ProductService productService;

    @Test
    void getUnknownIdReturns404() throws Exception {
        given(productService.findById(999L)).willThrow(new ProductNotFoundException(999L));

        mvc.perform(get("/api/products/999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://api.minimarket.example/problems/product-not-found"))
                .andExpect(jsonPath("$.title").value("Không tìm thấy sản phẩm"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Không tìm thấy hàng có id = 999"))
                .andExpect(jsonPath("$.instance").value("/api/products/999"));
    }

    @Test
    void unexpectedErrorReturns500ProblemAndLogsStackTrace(CapturedOutput output) throws Exception {
        given(productService.findById(4L)).willThrow(new IllegalStateException("SELECT * FROM products"));

        expectServerError(mvc.perform(get("/api/products/4")))
                .andExpect(content().string(not(containsString("SELECT"))));

        assertThat(output).contains("ERROR", "java.lang.IllegalStateException: SELECT * FROM products",
                "at com.minimarket");
    }

    @Test
    void springServerErrorIsLogged(CapturedOutput output) throws Exception {
        given(productService.findById(4L)).willThrow(new HttpMessageNotWritableException("cannot write"));

        expectServerError(mvc.perform(get("/api/products/4")));

        assertThat(output).contains("ERROR", "cannot write", "at com.minimarket");
    }

    @Test
    void viewControllerErrorIsNotTurnedIntoProblem() {
        assertThatThrownBy(() -> mvc.perform(get("/api/products/page"))).hasRootCauseInstanceOf(IllegalStateException.class);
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

    @ParameterizedTest
    @MethodSource("concurrencyFailures")
    void concurrencyFailureReturns409(ConcurrencyFailureException failure) throws Exception {
        given(productService.create(any())).willThrow(failure);

        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(body(1)))
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Dữ liệu vừa được cập nhật"))
                .andExpect(jsonPath("$.detail").value("Dữ liệu vừa được giao dịch khác cập nhật, vui lòng thử lại"));
    }

    private static List<ConcurrencyFailureException> concurrencyFailures() {
        return List.of(new CannotAcquireLockException("deadlock"), new OptimisticLockingFailureException("stale"));
    }

    @Test
    void invalidPriceReturns400WithoutCallingService() throws Exception {
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                        .content(body(100).replace("4500", "-5000")))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://api.minimarket.example/problems/validation"))
                .andExpect(jsonPath("$.errors.length()").value(1))
                .andExpect(jsonPath("$.errors.price").value("price phải > 0"));

        then(productService).shouldHaveNoInteractions();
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

    private static DataIntegrityViolationException writeFailure(ConstraintKind kind, String message) {
        SQLException cause = new SQLException(message);
        return new DataIntegrityViolationException(message,
                new ConstraintViolationException(message, cause, kind, null));
    }

    private static ResultActions expectServerError(ResultActions result) throws Exception {
        return result.andExpect(status().isInternalServerError())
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

        @GetMapping("/api/products/page")
        String page() {
            throw new IllegalStateException("page");
        }
    }
}
