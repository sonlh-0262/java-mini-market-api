package com.minimarket.web.admin;

import com.minimarket.config.StockProperties;
import com.minimarket.dto.CategoryResponse;
import com.minimarket.dto.ProductFilter;
import com.minimarket.dto.ProductResponse;
import com.minimarket.dto.SupplierResponse;
import com.minimarket.entity.ProductType;
import com.minimarket.exception.ConflictException;
import com.minimarket.exception.InvalidFieldException;
import com.minimarket.exception.NotFoundException;
import com.minimarket.service.CategoryService;
import com.minimarket.service.ProductService;
import com.minimarket.service.SupplierService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.PositiveOrZero;
import java.io.IOException;
import java.util.List;
import org.hibernate.exception.ConstraintViolationException;
import org.hibernate.exception.ConstraintViolationException.ConstraintKind;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.support.ExtendedServletRequestDataBinder;

@Controller
@RequestMapping("/admin/products")
public class AdminProductController {

    private static final int PAGE_SIZE = 10;
    private static final String FORM_VIEW = "admin/products/form";

    private final ProductService productService;
    private final CategoryService categoryService;
    private final SupplierService supplierService;
    private final StockProperties stock;

    public AdminProductController(ProductService productService, CategoryService categoryService,
                                  SupplierService supplierService, StockProperties stock) {
        this.productService = productService;
        this.categoryService = categoryService;
        this.supplierService = supplierService;
        this.stock = stock;
    }

    @InitBinder("productForm")
    void initProductForm(ExtendedServletRequestDataBinder binder) {
        binder.setHeaderPredicate(name -> false);
        binder.setDisallowedFields("id");
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
    }

    @ModelAttribute("categories")
    List<CategoryResponse> categories() {
        return categoryService.findAll();
    }

    @ModelAttribute("suppliers")
    List<SupplierResponse> suppliers() {
        return supplierService.findAll();
    }

    @ModelAttribute("productTypes")
    ProductType[] productTypes() {
        return ProductType.values();
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "") String keyword,
                       @RequestParam(defaultValue = "0") @PositiveOrZero int page, Model model) {
        model.addAttribute("page", productService.search(new ProductFilter(null, keyword),
                PageRequest.of(page, PAGE_SIZE, Sort.by("code"))));
        model.addAttribute("keyword", keyword);
        model.addAttribute("highlightThreshold", stock.highlightThreshold());
        return "admin/products/list";
    }

    @GetMapping("/new")
    public String createForm(Model model) {
        model.addAttribute("productForm", new ProductForm());
        return FORM_VIEW;
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("productForm") ProductForm form, BindingResult result,
                         RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return FORM_VIEW;
        }
        try {
            return redirectToList(productService.create(form.toRequest()), redirect);
        } catch (InvalidFieldException ex) {
            result.rejectValue(ex.getField(), ex.getKey(), ex.getArgs(), null);
        } catch (ConflictException ex) {
            result.rejectValue("code", "duplicate");
        } catch (DataIntegrityViolationException ex) {
            if (!violates(ex, ConstraintKind.UNIQUE)) {
                throw ex;
            }
            result.rejectValue("code", "duplicate");
        } catch (ConcurrencyFailureException ex) {
            result.reject("product.locked");
        }
        return FORM_VIEW;
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("productForm", ProductForm.from(productService.findById(id)));
        return FORM_VIEW;
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("productForm") ProductForm form,
                         BindingResult result, RedirectAttributes redirect) {
        form.setId(id);
        if (result.hasErrors()) {
            return FORM_VIEW;
        }
        try {
            return redirectToList(productService.update(id, form.toRequest(), form.getVersion()), redirect);
        } catch (InvalidFieldException ex) {
            result.rejectValue(ex.getField(), ex.getKey(), ex.getArgs(), null);
        } catch (ConflictException ex) {
            result.reject(ex.getKey(), ex.getArgs(), null);
        } catch (OptimisticLockingFailureException ex) {
            result.reject("product.edit-conflict");
        } catch (ConcurrencyFailureException ex) {
            result.reject("product.locked");
        }
        return FORM_VIEW;
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            productService.delete(id);
            redirect.addFlashAttribute("message", "product.deleted");
        } catch (DataIntegrityViolationException ex) {
            if (!violates(ex, ConstraintKind.FOREIGN_KEY)) {
                throw ex;
            }
            redirect.addFlashAttribute("message", "product.in-use");
        } catch (ConcurrencyFailureException ex) {
            redirect.addFlashAttribute("message", "product.locked");
        }
        return "redirect:/admin/products";
    }

    @ExceptionHandler(InvalidFieldException.class)
    void badRequest(HttpServletResponse response) throws IOException {
        response.sendError(HttpStatus.BAD_REQUEST.value());
    }

    @ExceptionHandler(NotFoundException.class)
    void notFound(HttpServletResponse response) throws IOException {
        response.sendError(HttpStatus.NOT_FOUND.value());
    }

    private static boolean violates(DataIntegrityViolationException ex, ConstraintKind kind) {
        return ex.getCause() instanceof ConstraintViolationException cause && cause.getKind() == kind;
    }

    private static String redirectToList(ProductResponse saved, RedirectAttributes redirect) {
        redirect.addFlashAttribute("message", "product.saved");
        redirect.addFlashAttribute("messageArg", saved.code());
        return "redirect:/admin/products";
    }
}
