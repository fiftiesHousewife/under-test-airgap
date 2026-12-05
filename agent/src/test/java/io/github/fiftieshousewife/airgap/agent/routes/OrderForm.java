package io.github.fiftieshousewife.airgap.agent.routes;

// The form a new order is posted as, which Spring binds the request's fields to by its setters
public class OrderForm {

    private String product;
    private int quantity;

    public String getProduct() {
        return product;
    }

    public void setProduct(final String product) {
        this.product = product;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(final int quantity) {
        this.quantity = quantity;
    }
}
