package app.sentinel.infrastructure;

import app.sentinel.application.CompartmentService;
import app.sentinel.application.port.CompartmentRepository;
import app.sentinel.domain.Compartment;
import app.sentinel.domain.RuleField;
import app.sentinel.domain.RuleOperator;

public final class SeedData {
    private final CompartmentRepository compartments;
    private final CompartmentService compartmentService;

    public SeedData(CompartmentRepository compartments, CompartmentService compartmentService) {
        this.compartments = compartments;
        this.compartmentService = compartmentService;
    }

    public void ensureDefaults() {
        if (!compartments.findAll().isEmpty()) {
            return;
        }
        Compartment work = compartmentService.create("Work", "Professional and recruiting mail");
        Compartment personal = compartmentService.create("Personal", "Friends and family");
        Compartment finance = compartmentService.create("Finance", "Invoices, payments, and statements");
        Compartment notifications = compartmentService.create("Notifications", "Newsletters and automated notices");
        Compartment shopping = compartmentService.create("Shopping", "Orders and shipping updates");
        compartmentService.addRule(finance.id(), "Invoice subject", RuleField.SUBJECT, RuleOperator.CONTAINS, "invoice", 80);
        compartmentService.addRule(notifications.id(), "Newsletter sender", RuleField.SENDER, RuleOperator.CONTAINS, "news@", 70);
        compartmentService.addRule(shopping.id(), "Shipping subject", RuleField.SUBJECT, RuleOperator.CONTAINS, "shipped", 70);
        compartmentService.addRule(work.id(), "Interview subject", RuleField.SUBJECT, RuleOperator.CONTAINS, "interview", 60);
        compartmentService.addRule(personal.id(), "Family sender", RuleField.SENDER, RuleOperator.CONTAINS, "family.example", 60);
    }
}
