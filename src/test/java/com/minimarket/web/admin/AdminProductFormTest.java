package com.minimarket.web.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minimarket.dto.ProductResponse;
import com.minimarket.fixtures.M5UiFixture;
import com.minimarket.repository.ProductRepository;
import com.minimarket.service.ProductService;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.w3c.dom.Element;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(username = "admin", roles = "ADMIN")
class AdminProductFormTest {

    private static final String FORM_ACTION = "//main/form[@method='post']/@action";
    private static final String FIELD_ERROR = "//span[@class='error-text']";
    private static final String FORM_ERROR = "//div[@class='error-summary']/p";
    private static final String CREATE_LINK = "//a[@href='/admin/products/new']";
    private static final String EDIT_LINK = "//a[contains(@href, '/edit')]";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private M5UiFixture fixture;

    @Autowired
    private ProductService productService;

    @MockitoSpyBean
    private ProductRepository productRepository;

    @BeforeEach
    void setUp() {
        fixture.load();
    }

    @AfterEach
    void tearDown() {
        fixture.clear();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "code     | ''    | Mã sản phẩm không được để trống",
            "code     | F01   | Mã hàng gồm TP, SS hoặc DM và 3 chữ số, ví dụ TP001",
            "code     | tp001 | Mã sản phẩm đã tồn tại",
            "name     | '   ' | Tên sản phẩm không được để trống",
            "type     | ''    | Loại hàng không được để trống",
            "categoryId | ''  | Danh mục không được để trống",
            "categoryId | 0   | Không tìm thấy danh mục 0",
            "quantity | ''    | Số lượng tồn không được để trống",
            "quantity | -1    | Số lượng tồn phải >= 0",
            "quantity | abc   | Giá trị của Số lượng tồn không hợp lệ",
            "price    | 0     | Đơn giá phải lớn hơn 0",
            "expDate  | ''    | Thực phẩm phải có hạn dùng",
            "expDate  | abc   | Giá trị của Hạn dùng không hợp lệ",
            "expDate  | 2026-11-30 | Hạn dùng phải >= ngày sản xuất",
            "mfgDate  | 0001-01-01 | Năm phải từ 1000 đến 9999",
            "supplierId | 0   | Không tìm thấy nhà cung cấp 0",
            "supplierId | abc | Giá trị của Nhà cung cấp không hợp lệ"
    })
    void invalidFieldRedisplaysFormWithMessage(String field, String value, String message) throws Exception {
        Map<String, String> input = validFood();
        input.put(field, value);
        long before = fixture.productCount();

        HtmlPage page = HtmlPage.of(submit("/admin/products", input).andExpect(status().isOk()));

        assertThat(page.text(FORM_ACTION)).isEqualTo("/admin/products");
        assertThat(page.count("//*[@name='" + field + "'][contains(@class, 'is-invalid')]")).isPositive();
        assertThat(page.count(FIELD_ERROR)).isEqualTo(1);
        assertThat(page.text(FIELD_ERROR)).isEqualTo(message);
        assertThat(page.text("//input[@name='producer']/@value")).isEqualTo("Giữ lại");
        assertThat(page.count("//select[@name='categoryId']/option")).isEqualTo(4);
        assertThat(fixture.productCount()).isEqualTo(before);
    }

    @Test
    void validProductIsSavedOnceAndMessageDisappearsAfterReload() throws Exception {
        Map<String, String> input = validFood();
        input.put("code", " tp010 ");
        MvcResult saved = submit("/admin/products", input)
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/admin/products"))
                .andReturn();

        HtmlPage list = HtmlPage.of(mvc.perform(get("/admin/products").flashAttrs(saved.getFlashMap())));
        HtmlPage reloaded = HtmlPage.of(mvc.perform(get("/admin/products")));

        assertThat(list.text("//p[@class='flash']")).isEqualTo("Đã lưu sản phẩm TP010");
        assertThat(reloaded.count("//p[@class='flash']")).isZero();
        assertThat(fixture.productCount()).isEqualTo(26);
        assertThat(fixture.product("TP010").getName()).isEqualTo("Trà xanh");
    }

    @Test
    void supplierIsChosenAndRemovedOnForm() throws Exception {
        HtmlPage create = HtmlPage.of(mvc.perform(get("/admin/products/new")));
        String supplier = "//select[@name='supplierId']/option";
        assertThat(create.count(supplier)).isEqualTo(2);
        assertThat(create.text(supplier + "[1]")).isEqualTo("-- Không có --");
        assertThat(create.text(supplier + "[2]")).isEqualTo("Sữa Việt");
        String supplierId = create.text(supplier + "[2]/@value");

        Map<String, String> input = validFood();
        input.put("supplierId", supplierId);
        submit("/admin/products", input).andExpect(status().isFound());
        Long id = fixture.product("TP010").getId();
        assertThat(productService.findById(id).supplierId()).hasToString(supplierId);

        Map<String, String> edit = renderedForm(id);
        assertThat(edit).containsEntry("supplierId", supplierId);
        edit.put("supplierId", "");
        submit("/admin/products/" + id, edit).andExpect(status().isFound());
        assertThat(productService.findById(id).supplierId()).isNull();
    }

    @Test
    void codeTakenBetweenCheckAndInsertIsReportedOnField() throws Exception {
        doReturn(false).when(productRepository).existsByCode("TP001");
        Map<String, String> input = validFood();
        input.put("code", "TP001");

        HtmlPage page = HtmlPage.of(submit("/admin/products", input).andExpect(status().isOk()));

        assertThat(page.text(FIELD_ERROR)).isEqualTo("Mã sản phẩm đã tồn tại");
    }

    @Test
    void lockFailureAsksToRetryAndKeepsInput() throws Exception {
        Long id = fixture.product("DM001").getId();
        Map<String, String> edit = renderedForm(id);
        doThrow(new CannotAcquireLockException("lock")).when(productRepository).save(any());
        doThrow(new CannotAcquireLockException("lock")).when(productRepository).saveAndFlush(any());

        HtmlPage created = HtmlPage.of(mvc.perform(form("/admin/products", validFood()).locale(Locale.ENGLISH)));
        HtmlPage updated = HtmlPage.of(mvc.perform(form("/admin/products/" + id, edit).locale(Locale.ENGLISH)));

        assertThat(created.text(FORM_ERROR)).isEqualTo("Sản phẩm đang được giao dịch khác cập nhật, vui lòng thử lại");
        assertThat(created.text("//input[@name='code']/@value")).isEqualTo("TP010");
        assertThat(updated.text(FORM_ERROR)).isEqualTo("Sản phẩm đang được giao dịch khác cập nhật, vui lòng thử lại");
    }

    @Test
    void browserChecksHalfTypedValuesBeforeSubmit() throws Exception {
        HtmlPage page = HtmlPage.of(mvc.perform(get("/admin/products/new")));

        assertThat(page.count("//main/form[@novalidate]")).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"TP001", "SS001", "DM001"})
    void editFormSubmittedUnchangedKeepsEveryField(String code) throws Exception {
        Long id = fixture.product(code).getId();
        ProductResponse before = productService.findById(id);

        submit("/admin/products/" + id, renderedForm(id))
                .andExpect(redirectedUrl("/admin/products"));

        assertThat(productService.findById(id)).isEqualTo(before);
    }

    @Test
    void invalidEditKeepsIdInActionAndCreatesNothing() throws Exception {
        Long id = fixture.product("DM001").getId();
        Map<String, String> input = renderedForm(id);
        input.put("name", "");
        input.put("quantity", "7");

        HtmlPage page = HtmlPage.of(submit("/admin/products/" + id, input).andExpect(status().isOk()));

        assertThat(page.text(FORM_ACTION)).isEqualTo("/admin/products/" + id);
        assertThat(page.text("//input[@name='quantity']/@value")).isEqualTo("7");
        assertThat(page.count("//nav[@class='navbar']//a[text()='EN']")).isZero();
        assertThat(page.text(FIELD_ERROR)).isEqualTo("Tên sản phẩm không được để trống");
        assertThat(fixture.productCount()).isEqualTo(25);
        assertThat(fixture.product("DM001").getQuantity()).isEqualTo(10);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "code | DM099     | Không được đổi mã sản phẩm DM001",
            "type | CROCKERY  | Không được đổi loại của sản phẩm DM001"
    })
    void codeAndTypeCannotBeChanged(String field, String value, String message) throws Exception {
        Long id = fixture.product("DM001").getId();
        Map<String, String> input = renderedForm(id);
        input.put(field, value);

        HtmlPage page = HtmlPage.of(submit("/admin/products/" + id, input).andExpect(status().isOk()));

        assertThat(page.text(FORM_ERROR)).isEqualTo(message);
    }

    @Test
    void staleFormDoesNotOverwriteNewerStock() throws Exception {
        Long id = fixture.product("DM001").getId();
        Map<String, String> first = renderedForm(id);
        Map<String, String> second = renderedForm(id);
        first.put("quantity", "8");
        second.put("price", "1200000");

        submit("/admin/products/" + id, first).andExpect(status().isFound());
        HtmlPage page = HtmlPage.of(submit("/admin/products/" + id, second).andExpect(status().isOk()));

        assertThat(page.text(FORM_ERROR)).isEqualTo("Sản phẩm vừa được người khác cập nhật. Hãy tải lại để xem dữ liệu mới.");
        assertThat(page.text("//div[@class='error-summary']/a/@href")).isEqualTo("/admin/products/" + id + "/edit");
        assertThat(fixture.product("DM001").getQuantity()).isEqualTo(8);
        assertThat(fixture.product("DM001").getPrice()).isEqualByComparingTo("1290000");
    }

    @Test
    void requestHeaderAndIdParameterAreNotBound() throws Exception {
        Map<String, String> input = validFood();
        input.put("price", "0");
        input.put("id", "99");
        input.remove("producer");

        HtmlPage page = HtmlPage.of(mvc.perform(form("/admin/products", input).header("producer", "header")));

        assertThat(page.text(FORM_ACTION)).isEqualTo("/admin/products");
        assertThat(page.text("//input[@name='producer']/@value")).isEmpty();
    }

    @Test
    void unknownProductReturns404() throws Exception {
        mvc.perform(get("/admin/products/0/edit")).andExpect(status().isNotFound());
        submit("/admin/products/0", validFood()).andExpect(status().isNotFound());
        mvc.perform(get("/admin/products/abc/edit")).andExpect(status().isBadRequest());
    }

    @Test
    void onlyAdminOpensAndSubmitsForms() throws Exception {
        Long id = fixture.product("DM001").getId();
        mvc.perform(get("/admin/products/new")).andExpect(status().isOk());
        mvc.perform(get("/admin/products/{id}/edit", id)).andExpect(status().isOk());
        HtmlPage adminList = HtmlPage.of(mvc.perform(get("/admin/products")));
        assertThat(adminList.count(CREATE_LINK)).isEqualTo(1);
        assertThat(adminList.count(EDIT_LINK)).isEqualTo(10);

        mvc.perform(get("/admin/products/new").with(user("staff").roles("STAFF"))).andExpect(status().isForbidden());
        mvc.perform(get("/admin/products/{id}/edit", id).with(user("staff").roles("STAFF")))
                .andExpect(status().isForbidden());
        mvc.perform(form("/admin/products", validFood()).with(user("staff").roles("STAFF")))
                .andExpect(status().isForbidden());
        mvc.perform(form("/admin/products/" + id, validFood()).with(user("staff").roles("STAFF")))
                .andExpect(status().isForbidden());
        HtmlPage staffList = HtmlPage.of(mvc.perform(get("/admin/products").with(user("staff").roles("STAFF")))
                .andExpect(status().isOk()));
        assertThat(staffList.count("//tbody/tr")).isEqualTo(10);
        assertThat(staffList.count(CREATE_LINK)).isZero();
        assertThat(staffList.count(EDIT_LINK)).isZero();
    }

    private Map<String, String> validFood() {
        Map<String, String> input = new LinkedHashMap<>();
        input.put("version", "0");
        input.put("code", "TP010");
        input.put("name", "Trà xanh");
        input.put("type", "FOOD");
        input.put("categoryId", fixture.categoryId("Thực phẩm").toString());
        input.put("quantity", "20");
        input.put("price", "12000");
        input.put("mfgDate", "2026-12-01");
        input.put("expDate", "2027-12-01");
        input.put("producer", "Giữ lại");
        return input;
    }

    private Map<String, String> renderedForm(Long id) throws Exception {
        HtmlPage page = HtmlPage.of(mvc.perform(get("/admin/products/{id}/edit", id)));
        String inputs = "//input[@name][not(@type='radio') or @checked] | //select/option[@selected]";
        Map<String, String> input = new LinkedHashMap<>();
        for (int i = 0; i < page.count(inputs); i++) {
            Element element = page.element(inputs, i);
            String name = element.getTagName().equals("option")
                    ? ((Element) element.getParentNode()).getAttribute("name") : element.getAttribute("name");
            input.put(name, element.getAttribute("value"));
        }
        return input;
    }

    private ResultActions submit(String url, Map<String, String> input) throws Exception {
        return mvc.perform(form(url, input));
    }

    private static MockHttpServletRequestBuilder form(String url, Map<String, String> input) {
        MockHttpServletRequestBuilder request = post(url).with(csrf());
        input.forEach(request::param);
        return request;
    }
}
