package com.minimarket.config;

import com.minimarket.entity.Supplier;
import java.util.List;
import java.util.Properties;

public class SupplierDirectory {

    private List<Supplier> suppliers = List.of();
    private Properties contactEmails = new Properties();

    public List<Supplier> getSuppliers() {
        return suppliers;
    }

    public void setSuppliers(List<Supplier> suppliers) {
        this.suppliers = List.copyOf(suppliers);
    }

    public Properties getContactEmails() {
        return contactEmails;
    }

    public void setContactEmails(Properties contactEmails) {
        this.contactEmails = contactEmails;
    }
}
