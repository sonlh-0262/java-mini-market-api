package com.minimarket.service;

import com.minimarket.dto.SupplierResponse;
import com.minimarket.repository.SupplierRepository;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SupplierService {

    private final SupplierRepository supplierRepository;

    public SupplierService(SupplierRepository supplierRepository) {
        this.supplierRepository = supplierRepository;
    }

    @Transactional(readOnly = true)
    public List<SupplierResponse> findAll() {
        return supplierRepository.findAll(Sort.by("name")).stream()
                .map(s -> new SupplierResponse(s.getId(), s.getName()))
                .toList();
    }
}
