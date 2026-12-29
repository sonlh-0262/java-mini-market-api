package com.minimarket.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minimarket.config.JwtConfig;
import com.minimarket.config.SecurityConfig;
import com.minimarket.exception.ErrorMessageResolver;
import com.minimarket.exception.ProblemDetailSecurityHandler;
import com.minimarket.exception.InsufficientStockException;
import com.minimarket.service.StockMovementService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(StockMovementController.class)
@ActiveProfiles("test")
@Import({ErrorMessageResolver.class, JwtConfig.class, ProblemDetailSecurityHandler.class,
        SecurityConfig.class})
@WithMockUser(roles = "ADMIN")
class StockMovementControllerTest {

    private static final String BODY = """
            {"type":"OUT","productId":3,"quantity":5}""";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private StockMovementService stockMovementService;

    @Test
    void insufficientStockReturns409Problem() throws Exception {
        given(stockMovementService.move(any(), any())).willThrow(new InsufficientStockException("DM001", 5, 2));

        send(BODY)
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://api.minimarket.example/problems/insufficient-stock"))
                .andExpect(jsonPath("$.title").value("Không đủ hàng trong kho"))
                .andExpect(jsonPath("$.detail").value("Không đủ tồn kho DM001: còn 2, yêu cầu 5"))
                .andExpect(jsonPath("$.productCode").value("DM001"))
                .andExpect(jsonPath("$.requested").value(5))
                .andExpect(jsonPath("$.available").value(2))
                .andExpect(jsonPath("$.instance").value("/api/stock-movements"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "\"quantity\":5  | \"quantity\":0     | quantity  | quantity phải > 0",
            "\"quantity\":5  | \"quantity\":-1    | quantity  | quantity phải > 0",
            "\"quantity\":5  | \"quantity\":null  | quantity  | quantity không được để trống",
            "\"productId\":3 | \"productId\":null | productId | productId không được để trống",
            "\"OUT\"         | null               | type      | type không được để trống"
    })
    void invalidFieldReturns400(String valid, String invalid, String field, String message) throws Exception {
        send(BODY.replace(valid, invalid))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("https://api.minimarket.example/problems/validation"))
                .andExpect(jsonPath("$.errors.length()").value(1))
                .andExpect(jsonPath("$.errors." + field).value(message));

        then(stockMovementService).shouldHaveNoInteractions();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "\"quantity\":5 | \"quantity\":5.7",
            "\"OUT\"        | \"SELL\"",
            "}             | ''"
    })
    void unreadableBodyReturns400(String valid, String invalid) throws Exception {
        send(BODY.replace(valid, invalid))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

        then(stockMovementService).shouldHaveNoInteractions();
    }

    private ResultActions send(String body) throws Exception {
        return mvc.perform(post("/api/stock-movements").contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
