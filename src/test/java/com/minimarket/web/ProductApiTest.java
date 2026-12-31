package com.minimarket.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minimarket.entity.Electronics;
import com.minimarket.entity.Food;
import com.minimarket.entity.Product;
import com.minimarket.fixtures.M3RestFixture;
import com.minimarket.repository.ProductRepository;
import com.minimarket.service.InventoryService;
import jakarta.persistence.EntityManagerFactory;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(roles = "ADMIN")
class ProductApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private M3RestFixture fixture;

    @Autowired
    private ProductRepository products;

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        fixture.load();
    }

    @AfterEach
    void tearDown() {
        fixture.clear();
    }

    @Test
    void listReturnsFixture() throws Exception {
        mvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.content[*].code", contains("SS001", "DM001", "TP001")))
                .andExpect(jsonPath("$.content[*].type", contains("CROCKERY", "ELECTRONICS", "FOOD")))
                .andExpect(jsonPath("$.content[*].vatRate", contains(0.10, 0.10, 0.05)))
                .andExpect(jsonPath("$.page.size").value(20))
                .andExpect(jsonPath("$.page.totalElements").value(3));
    }

    @Test
    void getReturnsProductById() throws Exception {
        Long id = fixture.productId("TP001");

        mvc.perform(get("/api/products/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.code").value("TP001"))
                .andExpect(jsonPath("$.quantity").value(12))
                .andExpect(jsonPath("$.supplierId").value(fixture.supplierId()))
                .andExpect(jsonPath("$.categoryId").value(fixture.categoryId("Thực phẩm")));
    }

    @Test
    void unknownIdReturns404() throws Exception {
        long unknownId = deletedId();

        assertProductNotFound(mvc.perform(get("/api/products/{id}", unknownId)), unknownId);
        assertProductNotFound(mvc.perform(delete("/api/products/{id}", unknownId)), unknownId);
        assertProductNotFound(mvc.perform(delete("/api/products/{id}", unknownId).header("If-Match", "\"0\"")), unknownId);
        assertProductNotFound(send(put("/api/products/{id}", unknownId).header("If-Match", "\"0\""),
                food("TP090", "32000")), unknownId);
    }

    @Test
    void englishClientGetsEnglishNotFoundProblem() throws Exception {
        long unknownId = deletedId();

        assertProblem(mvc.perform(get("/api/products/{id}", unknownId).header("Accept-Language", "en")), 404)
                .andExpect(jsonPath("$.title").value("Product Not Found"))
                .andExpect(jsonPath("$.detail").value("Product with id = " + unknownId + " was not found"));
    }

    @ParameterizedTest
    @CsvSource({
            "FOOD, '', TP001",
            "FOOD, SỮA, TP001",
            "FOOD, ' tp001 ', TP001",
            "ELECTRONICS, dm0, DM001",
            "'', minh, SS001"
    })
    void listFiltersByTypeAndNameOrCode(String type, String keyword, String expectedCode) throws Exception {
        mvc.perform(get("/api/products").param("type", type).param("q", keyword))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].code", contains(expectedCode)));
    }

    @ParameterizedTest
    @CsvSource({"Type, FOOD", "Type, event", "Q, xyz"})
    void listIgnoresHeadersNamedLikeFilters(String header, String value) throws Exception {
        mvc.perform(get("/api/products").header(header, value))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(3));
    }

    @ParameterizedTest
    @ValueSource(strings = {"xyz", "%", "_"})
    void listWithoutMatchReturnsEmptyArray(String keyword) throws Exception {
        mvc.perform(get("/api/products").param("type", "FOOD").param("q", keyword))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", empty()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"%", "_", "\\"})
    void wildcardIsSearchedAsPlainText(String keyword) throws Exception {
        mvc.perform(get("/api/products").param("q", keyword))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", empty()));
    }

    @ParameterizedTest
    @CsvSource({
            "type=TOY, Giá trị của type không hợp lệ",
            "page=abc, Giá trị của page không hợp lệ",
            "size=abc, Giá trị của size không hợp lệ",
            "page=-1, page phải >= 0",
            "size=0, size phải > 0",
            "size=101, size phải <= 100",
            "page=2147483647, Số trang quá lớn",
            "sort=abc, Không hỗ trợ sắp xếp theo abc"
    })
    void invalidParameterIsNamedInDetail(String query, String detail) throws Exception {
        assertProblem(mvc.perform(get("/api/products?" + query)), 400)
                .andExpect(jsonPath("$.detail").value(detail))
                .andExpect(jsonPath("$.type").value("https://api.minimarket.example/problems/validation"))
                .andExpect(jsonPath("$.errors.length()").value(1))
                .andExpect(jsonPath("$.errors." + query.split("=")[0]).value(detail));
    }

    @Test
    void nonNumericIdReturns400() throws Exception {
        assertProblem(mvc.perform(get("/api/products/abc")), 400)
                .andExpect(jsonPath("$.detail").value("Giá trị của id không hợp lệ"))
                .andExpect(jsonPath("$.errors.id").value("Giá trị của id không hợp lệ"));
    }

    @Test
    void secondPageIsSortedByPriceDescWithTwoStatements() throws Exception {
        fixture.loadSamples(25);
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        mvc.perform(get("/api/products?page=1&size=10&sort=price,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.size").value(10))
                .andExpect(jsonPath("$.page.number").value(1))
                .andExpect(jsonPath("$.page.totalElements").value(28))
                .andExpect(jsonPath("$.page.totalPages").value(3))
                .andExpect(jsonPath("$.content[*].price", contains(
                        18000.0, 17000.0, 16000.0, 15000.0, 14000.0, 13000.0, 12000.0, 11000.0, 10000.0, 9000.0)));

        assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
    }

    @Test
    void equalSortValuesAreOrderedById() throws Exception {
        fixture.loadSamples(25);

        mvc.perform(get("/api/products?type=FOOD&q=mẫu&size=3&sort=quantity,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].code", contains("TP101", "TP102", "TP103")));
    }

    @Test
    void filteredPagesHaveNoMissingOrDuplicateProducts() throws Exception {
        fixture.loadSamples(5);
        String[][] pages = {{"TP101", "TP102"}, {"TP103", "TP104"}, {"TP105"}};

        for (int page = 0; page < pages.length; page++) {
            mvc.perform(get("/api/products?type=FOOD&q=MẪU&size=2&sort=quantity,desc").param("page", "" + page))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[*].code", contains(pages[page])))
                    .andExpect(jsonPath("$.page.number").value(page))
                    .andExpect(jsonPath("$.page.size").value(2))
                    .andExpect(jsonPath("$.page.totalElements").value(5))
                    .andExpect(jsonPath("$.page.totalPages").value(3));
        }
    }

    @Test
    void pageSizeUpTo100IsAccepted() throws Exception {
        mvc.perform(get("/api/products?size=100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.size").value(100));
    }

    @Test
    void everyInvalidParameterHasItsOwnError() throws Exception {
        assertProblem(mvc.perform(get("/api/products?page=-1&size=500")), 400)
                .andExpect(jsonPath("$.detail").value("page phải >= 0; size phải <= 100"))
                .andExpect(jsonPath("$.errors.length()").value(2))
                .andExpect(jsonPath("$.errors.page").value("page phải >= 0"))
                .andExpect(jsonPath("$.errors.size").value("size phải <= 100"));
        assertProblem(mvc.perform(get("/api/products?type=TOY")), 400)
                .andExpect(jsonPath("$.errors.type").value("Giá trị của type không hợp lệ"));
        assertProblem(mvc.perform(get("/api/products?page=abc")), 400)
                .andExpect(jsonPath("$.type").value("https://api.minimarket.example/problems/validation"))
                .andExpect(jsonPath("$.errors.page").value("Giá trị của page không hợp lệ"));
    }

    @Test
    void everyInvalidFieldHasItsOwnError() throws Exception {
        String body = food("tp1", "-5000");

        for (MockHttpServletRequestBuilder request : List.of(post("/api/products"),
                putCurrent(fixture.productId("TP001")))) {
            assertProblem(send(request, body), 400)
                    .andExpect(jsonPath("$.detail").value(
                            "Mã hàng gồm TP, SS hoặc DM và 3 chữ số, ví dụ TP001; price phải > 0"))
                    .andExpect(jsonPath("$.errors.length()").value(2))
                    .andExpect(jsonPath("$.errors.code").value("Mã hàng gồm TP, SS hoặc DM và 3 chữ số, ví dụ TP001"))
                    .andExpect(jsonPath("$.errors.price").value("price phải > 0"));
        }

        assertUnchanged();
    }

    @RepeatedTest(20)
    void fieldBreakingTwoConstraintsAlwaysHasSameError() throws Exception {
        String body = food("TP090", "-0.001").replace("Mì Hảo Hảo", " ".repeat(101));

        assertProblem(send(post("/api/products"), body), 400)
                .andExpect(jsonPath("$.errors.name").value("name không được để trống"))
                .andExpect(jsonPath("$.errors.price").value(
                        "price có tối đa 10 chữ số phần nguyên và 2 chữ số thập phân"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"sort=abc,asc", "sort=category.name", "sort=price,desc&sort=abc", "page=2147483647",
            "page=-1", "page=abc", "size=0", "size=-1", "size=abc"})
    void invalidSortOrPageReturns400(String query) throws Exception {
        assertProblem(mvc.perform(get("/api/products?" + query)), 400);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "\"categoryId\":       | \"categoryId\":-  | categoryId",
            "\"supplierId\":       | \"supplierId\":-  | supplierId",
            "2026-09-01            | 0999-09-01        | mfgDate",
            "2027-03-01            | +10000-03-01      | expDate",
            "2027-03-01            | 2026-08-31        | expDate",
            "'\"expDate\":\"2027-03-01\",' | ''         | expDate"
    })
    void invalidBodyValueNamesField(String valid, String invalid, String field) throws Exception {
        assertProblem(send(post("/api/products"), food("TP090", "5000").replace(valid, invalid)), 400)
                .andExpect(jsonPath("$.type").value("https://api.minimarket.example/problems/validation"))
                .andExpect(jsonPath("$.errors.length()").value(1))
                .andExpect(jsonPath("$.errors." + field).isNotEmpty());
    }

    @Test
    void updateCannotRemoveExpiryDate() throws Exception {
        Long id = fixture.productId("TP001");
        String body = food("TP001", "33000").replace("\"2027-03-01\"", "null");

        assertProblem(send(putCurrent(id), body), 400)
                .andExpect(jsonPath("$.detail").value("Thực phẩm phải có hạn dùng"))
                .andExpect(jsonPath("$.errors.expDate").value("Thực phẩm phải có hạn dùng"));
        assertProblem(send(putCurrent(id).header("Accept-Language", "en"), body), 400)
                .andExpect(jsonPath("$.detail").value("Food must have an expiry date"));
        mvc.perform(get("/api/products/{id}", id)).andExpect(jsonPath("$.price").value(32000));
    }

    @Test
    void ignoreCaseOnNumericSortIsAccepted() throws Exception {
        mvc.perform(get("/api/products?sort=price,desc,ignorecase"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].code", contains("DM001", "SS001", "TP001")));
    }

    @Test
    void etagIsReusedUntilProductChanges() throws Exception {
        Long id = fixture.productId("TP001");
        String etag = etag(id);

        mvc.perform(get("/api/products/{id}", id).header("If-None-Match", etag))
                .andExpect(status().isNotModified())
                .andExpect(content().string(""));

        send(putCurrent(id), food("TP001", "33000")).andExpect(status().isOk());

        mvc.perform(get("/api/products/{id}", id).header("If-None-Match", etag))
                .andExpect(status().isOk())
                .andExpect(header().string("ETag", not(etag)))
                .andExpect(jsonPath("$.price").value(33000));
    }

    @Test
    void staleIfMatchDoesNotOverwriteStock() throws Exception {
        Long id = fixture.productId("TP001");
        String staleEtag = etag(id);
        inventoryService.exportStock("TP001", 5);

        assertProblem(send(put("/api/products/{id}", id).header("If-Match", staleEtag),
                food("TP001", "33000")), 412)
                .andExpect(jsonPath("$.detail", containsString("đã thay đổi")));

        Product milk = products.findById(id).orElseThrow();
        assertThat(milk.getQuantity()).isEqualTo(7);
        assertThat(milk.getPrice()).isEqualByComparingTo("32000");
    }

    @Test
    void putWithoutIfMatchReturns428() throws Exception {
        assertProblem(send(put("/api/products/{id}", fixture.productId("TP001")), food("TP001", "33000")), 428)
                .andExpect(jsonPath("$.detail", containsString("If-Match")));

        assertUnchanged();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "TP001 | \"mfgDate\":\"2026-12-01\",\"expDate\":\"2027-01-15\"",
            "SS001 | \"producer\":\"Minh Long\",\"importDate\":\"2026-11-01\"",
            "DM001 | \"warrantyMonths\":12,\"powerKw\":0.7"
    })
    void puttingBackGetBodyKeepsTypeFields(String code, String typeFields) throws Exception {
        Long id = fixture.productId(code);
        String body = body(id);
        assertThat(body).contains(typeFields);

        send(putCurrent(id), body).andExpect(status().isOk());

        assertThat(body(id)).isEqualTo(body);
    }

    @Test
    void currentIfMatchUpdatesAndReturnsNewEtag() throws Exception {
        Long id = fixture.productId("TP001");
        String etag = etag(id);

        String newEtag = send(put("/api/products/{id}", id).header("If-Match", etag), food("TP001", "33000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(33000))
                .andExpect(jsonPath("$.version").doesNotExist())
                .andReturn().getResponse().getHeader("ETag");

        assertThat(newEtag).isNotEqualTo(etag).isEqualTo(etag(id));
        assertProblem(send(put("/api/products/{id}", id).header("If-Match", etag),
                food("TP001", "34000")), 412);
        send(put("/api/products/{id}", id).header("If-Match", newEtag), food("TP001", "34000"))
                .andExpect(status().isOk());
    }

    @Test
    void createdEtagCanBeUsedForUpdate() throws Exception {
        String etag = send(post("/api/products"), food("TP090", "4500"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("ETag");

        assertThat(etag).isEqualTo(etag(fixture.productId("TP090")));
    }

    @Test
    void deleteWithStaleIfMatchKeepsProduct() throws Exception {
        Long id = fixture.productId("TP001");
        String staleEtag = etag(id);
        inventoryService.exportStock("TP001", 5);

        assertProblem(mvc.perform(delete("/api/products/{id}", id).header("If-Match", staleEtag)), 412);
        assertThat(products.existsById(id)).isTrue();

        mvc.perform(delete("/api/products/{id}", id).header("If-Match", etag(id))).andExpect(status().isNoContent());
        assertThat(products.existsById(id)).isFalse();
    }

    @Test
    void deletingReferencedProductReturns409() throws Exception {
        Long id = fixture.productId("TP001");
        jdbc.execute("create table product_refs (product_id bigint, foreign key (product_id) references products (id))");
        try {
            jdbc.update("insert into product_refs values (?)", id);

            assertProblem(mvc.perform(delete("/api/products/{id}", id)), 409)
                    .andExpect(jsonPath("$.detail", containsString("đang được dùng")));
            assertUnchanged();
        } finally {
            jdbc.execute("drop table product_refs");
        }
    }

    @Test
    void createUpdateDeleteFood() throws Exception {
        String location = send(post("/api/products"), food("TP090", "4500"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("TP090"))
                .andReturn().getResponse().getHeader("Location");
        Long id = fixture.productId("TP090");
        assertThat(location).endsWith("/api/products/" + id);

        send(putCurrent(id), food("TP090", "5000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(5000));
        assertThat(products.findById(id).orElseThrow().getPrice()).isEqualByComparingTo("5000");

        mvc.perform(delete(location))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        assertProblem(mvc.perform(get(location)), 404);
        assertThat(products.existsByCode("TP090")).isFalse();
    }

    @Test
    void createElectronicsStoresTypeFields() throws Exception {
        send(post("/api/products"), """
                {"code":"DM090","name":"Ấm siêu tốc","type":"ELECTRONICS","quantity":5,"price":350000,
                 "categoryId":%d,"warrantyMonths":12,"powerKw":1.8}""".formatted(fixture.categoryId("Điện máy")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/" + fixture.productId("DM090"))))
                .andExpect(jsonPath("$.type").value("ELECTRONICS"))
                .andExpect(jsonPath("$.vatRate").value(0.10));

        Electronics saved = (Electronics) products.findByCode("DM090").orElseThrow();
        assertThat(saved.getWarrantyMonths()).isEqualTo(12);
        assertThat(saved.getPowerKw()).isEqualTo(1.8);
    }

    @Test
    void electronicsWithoutTypeFieldsIsAccepted() throws Exception {
        send(post("/api/products"), """
                {"code":"DM090","name":"Quạt","type":"ELECTRONICS","quantity":0,"price":1,"categoryId":%d}"""
                .formatted(fixture.categoryId("Điện máy")))
                .andExpect(status().isCreated());
    }

    @Test
    void infinitePowerReturns400() throws Exception {
        assertProblem(send(post("/api/products"), """
                {"code":"DM090","name":"Quạt","type":"ELECTRONICS","quantity":0,"price":1,"categoryId":%d,
                 "powerKw":1e999}""".formatted(fixture.categoryId("Điện máy"))), 400);

        assertUnchanged();
    }

    @Test
    void putReplacesTypeFields() throws Exception {
        Long id = fixture.productId("TP001");

        send(putCurrent(id), """
                {"code":" tp001 ","name":"Sữa mới","type":"FOOD","quantity":7,"price":33000,
                 "categoryId":%d,"expDate":"2027-02-01"}""".formatted(fixture.categoryId("Đồ sứ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Sữa mới"))
                .andExpect(jsonPath("$.quantity").value(7))
                .andExpect(jsonPath("$.categoryId").value(fixture.categoryId("Đồ sứ")));

        Food saved = (Food) products.findById(id).orElseThrow();
        assertThat(saved.getMfgDate()).isNull();
        assertThat(saved.getExpDate()).isEqualTo(LocalDate.parse("2027-02-01"));
        assertThat(saved.getSupplier()).isNull();
    }

    @Test
    void codeIsNormalizedBeforeLengthCheck() throws Exception {
        send(post("/api/products"), food(" ".repeat(16) + "tp090", "1000"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("TP090"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"TP001", "tp001", " TP001 "})
    void duplicateCodeReturns409(String code) throws Exception {
        assertProblem(send(post("/api/products"), food(code, "1000")), 409)
                .andExpect(jsonPath("$.detail").value("Mã sản phẩm TP001 đã tồn tại"));

        assertUnchanged();
    }

    @Test
    void changingCodeOrTypeReturns409() throws Exception {
        Long id = fixture.productId("TP001");

        assertProblem(send(putCurrent(id), food("TP091", "1000")), 409);
        assertProblem(send(putCurrent(id),
                food("TP001", "1000").replace("FOOD", "CROCKERY")), 409);

        assertUnchanged();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "\"quantity\":100      | \"quantity\":-1",
            "\"quantity\":100      | \"qty\":100",
            "\"quantity\":100      | \"quantity\":5.7",
            "\"FOOD\"              | 0",
            "\"price\":4500        | \"price\":0",
            "\"price\":4500        | \"price\":12345678901",
            "\"FOOD\"              | \"TOY\"",
            "\"FOOD\"              | null",
            "\"TP090\"             | null",
            "\"TP090\"             | \"\"",
            "\"TP090\"             | \"   \"",
            "\"TP090\"             | \"F001\"",
            "\"Mì Hảo Hảo\"        | null",
            "\"Mì Hảo Hảo\"        | \"\"",
            "\"Mì Hảo Hảo\"        | \"   \"",
            "\"2027-03-01\"        | \"2026-08-31\"",
            "\"2027-03-01\"        | \"+10000-01-01\"",
            "\"2026-09-01\"        | \"0999-12-31\"",
            "\"categoryId\":       | \"categoryId\":-",
            "\"supplierId\":       | \"supplierId\":-",
            "}                     | ''"
    })
    void invalidBodyReturns400(String valid, String invalid) throws Exception {
        String body = food("TP090", "4500");
        String broken = body.replace(valid, invalid);
        assertThat(broken).isNotEqualTo(body);

        assertProblem(send(post("/api/products"), broken), 400);
        assertProblem(send(putCurrent(fixture.productId("TP001")),
                broken.replace("TP090", "TP001")), 400);

        assertUnchanged();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "\"quantity\":100      | \"quantity\":-1       | quantity phải >= 0",
            "\"price\":4500        | \"price\":0           | price phải > 0",
            "\"price\":4500        | \"price\":12345678901 | price có tối đa 10 chữ số phần nguyên và 2 chữ số thập phân",
            "\"TP090\"             | null                  | code không được để trống",
            "\"TP090\"             | \"   \"               | Mã hàng gồm TP, SS hoặc DM và 3 chữ số, ví dụ TP001",
            "\"FOOD\"              | null                  | type không được để trống",
            "\"Mì Hảo Hảo\"        | \"   \"               | name không được để trống",
            "\"FOOD\"              | \"TOY\"               | Không đọc được nội dung gửi lên, hãy kiểm tra cú pháp JSON và kiểu dữ liệu"
    })
    void invalidFieldIsNamedInDetail(String valid, String invalid, String detail) throws Exception {
        assertProblem(send(post("/api/products"), food("TP090", "4500").replace(valid, invalid)), 400)
                .andExpect(jsonPath("$.detail").value(detail));
    }

    @Test
    void nameLongerThan100Returns400() throws Exception {
        String body = food("TP090", "4500").replace("Mì Hảo Hảo", "a".repeat(101));

        assertProblem(send(post("/api/products"), body), 400)
                .andExpect(jsonPath("$.detail").value("name dài tối đa 100 ký tự"));
        assertProblem(send(putCurrent(fixture.productId("TP001")), body.replace("TP090", "TP001")), 400);
        assertUnchanged();

        send(post("/api/products"), body.replace("a".repeat(101), "a".repeat(100))).andExpect(status().isCreated());
    }

    @Test
    void wrongContentTypeReturns415() throws Exception {
        assertProblem(mvc.perform(post("/api/products").contentType(MediaType.TEXT_PLAIN)
                .content(food("TP090", "4500"))), 415)
                .andExpect(jsonPath("$.detail").value("Không hỗ trợ kiểu nội dung text/plain;charset=UTF-8"));

        assertUnchanged();
    }

    @Test
    void brokenJsonReturns400() throws Exception {
        assertProblem(send(post("/api/products"), "{\"code\":"), 400)
                .andExpect(jsonPath("$.detail").value(
                        "Không đọc được nội dung gửi lên, hãy kiểm tra cú pháp JSON và kiểu dữ liệu"));

        assertUnchanged();
    }

    @Test
    void unknownUrlReturns404Problem() throws Exception {
        assertProblem(mvc.perform(get("/api/products/1/khong-ton-tai")), 404)
                .andExpect(jsonPath("$.detail").value("Không tìm thấy đường dẫn này"))
                .andExpect(jsonPath("$.instance").value("/api/products/1/khong-ton-tai"));
    }

    @Test
    void wrongMethodReturns405WithAllow() throws Exception {
        assertProblem(send(put("/api/products"), food("TP090", "4500")), 405)
                .andExpect(header().string("Allow", allOf(containsString("GET"), containsString("POST"))))
                .andExpect(jsonPath("$.detail").value("Đường dẫn này không hỗ trợ phương thức PUT"));

        assertUnchanged();
    }

    @Test
    void concurrentCreatesWithSameCodeKeepOneProduct() throws Exception {
        int threads = 10;
        String body = food("TP090", "4500");
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            results.add(pool.submit(() -> {
                start.await();
                return send(post("/api/products").with(user("admin").roles("ADMIN")), body).andReturn().getResponse().getStatus();
            }));
        }
        start.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(60, TimeUnit.SECONDS)).isTrue();
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> result : results) {
            statuses.add(result.get());
        }

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(products.count()).isEqualTo(4);
    }

    @Test
    void unsupportedAcceptIsRejectedBeforeWriting() throws Exception {
        assertProblem(send(post("/api/products").accept(MediaType.APPLICATION_XML), food("TP090", "5000")), 406);
        assertProblem(send(putCurrent(fixture.productId("TP001")).accept(MediaType.APPLICATION_XML),
                food("TP001", "5000")), 406);

        assertUnchanged();
    }

    private String etag(Long id) throws Exception {
        String etag = mvc.perform(get("/api/products/{id}", id))
                .andExpect(status().isOk())
                .andReturn().getResponse().getHeader("ETag");
        assertThat(etag).isNotBlank();
        return etag;
    }

    private MockHttpServletRequestBuilder putCurrent(Long id) throws Exception {
        return put("/api/products/{id}", id).header("If-Match", etag(id));
    }

    private String body(Long id) throws Exception {
        return mvc.perform(get("/api/products/{id}", id)).andReturn().getResponse().getContentAsString();
    }

    private long deletedId() {
        Long id = fixture.productId("DM001");
        products.deleteById(id);
        return id;
    }

    private String food(String code, String price) {
        return """
                {"code":"%s","name":"Mì Hảo Hảo","type":"FOOD","quantity":100,"price":%s,"categoryId":%d,
                 "mfgDate":"2026-09-01","expDate":"2027-03-01","supplierId":%d}"""
                .formatted(code, price, fixture.categoryId("Thực phẩm"), fixture.supplierId());
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static ResultActions assertProblem(ResultActions result, int status) throws Exception {
        return result.andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    private static void assertProductNotFound(ResultActions result, long id) throws Exception {
        assertProblem(result, 404)
                .andExpect(jsonPath("$.type").value("https://api.minimarket.example/problems/product-not-found"))
                .andExpect(jsonPath("$.title").value("Không tìm thấy sản phẩm"))
                .andExpect(jsonPath("$.detail").value("Không tìm thấy hàng có id = " + id))
                .andExpect(jsonPath("$.instance").value("/api/products/" + id));
    }

    private void assertUnchanged() {
        assertThat(products.count()).isEqualTo(3);
        Product milk = products.findByCode("TP001").orElseThrow();
        assertThat(milk.getName()).isEqualTo("Sữa tươi Vinamilk");
        assertThat(milk.getQuantity()).isEqualTo(12);
        assertThat(milk.getPrice()).isEqualByComparingTo("32000");
    }
}
