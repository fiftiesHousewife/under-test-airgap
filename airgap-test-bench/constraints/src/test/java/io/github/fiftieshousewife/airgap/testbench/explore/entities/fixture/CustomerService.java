package io.github.fiftieshousewife.airgap.testbench.explore.entities.fixture;

public final class CustomerService {

    private final CustomerStore customers;

    public CustomerService(final CustomerStore customers) {
        this.customers = customers;
    }

    public Customer open(final String name) {
        if (name.isEmpty()) {
            throw new IllegalArgumentException("A customer has a name");
        }
        return customers.save(new Customer());
    }

    public Customer find(final long id) {
        return customers.findById(id);
    }
}
