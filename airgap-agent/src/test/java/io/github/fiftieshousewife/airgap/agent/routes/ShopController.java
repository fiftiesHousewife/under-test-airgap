package io.github.fiftieshousewife.airgap.agent.routes;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;

// A controller of the kinds of routes an old application maps: a search by a named field, a form posted to an object
// with setters, a page by an id in its path, two handlers on one path chosen by a parameter, and a JSON body.
@SuppressFBWarnings(value = "SPRING_ENDPOINT", justification = "A test controller no request ever reaches")
@Controller
class ShopController {

    @GetMapping("/orders/search")
    String search(@RequestParam("customer") final String customer, @RequestParam(name = "page") final int page) {
        return "orders";
    }

    @PostMapping("/orders")
    String place(final OrderForm form) {
        return "redirect:/orders";
    }

    @GetMapping("/orders/{id}")
    String show(@PathVariable("id") final long id) {
        return "order";
    }

    @PutMapping("/orders/{id}/note")
    String note(@PathVariable("id") final long id, @RequestParam("notify") final boolean notify,
            @RequestBody final OrderNote note) {
        return "order";
    }

    @RequestMapping(value = "/orders/admin", method = RequestMethod.POST, params = "action=cancel")
    String cancel(@RequestParam("id") final long id) {
        return "orders";
    }

    @RequestMapping(value = "/orders/admin", method = RequestMethod.POST, params = "action=refund")
    String refund(@RequestParam("id") final long id) {
        return "orders";
    }
}
