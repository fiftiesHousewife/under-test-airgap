package example.ledger;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
class LedgerController {

	private final Ledger ledger;

	LedgerController(Ledger ledger) {
		this.ledger = ledger;
	}

	@GetMapping("/")
	String accounts(Model model) {
		model.addAttribute("accounts", ledger.accounts());
		return "accounts";
	}

	@GetMapping("/accounts/{id}")
	String account(@PathVariable int id, Model model) {
		model.addAttribute("id", id);
		model.addAttribute("entries", ledger.entries(id));
		model.addAttribute("balance", ledger.balance(id));
		return "account";
	}

	@PostMapping("/accounts/{id}/entries")
	String book(@PathVariable int id, @RequestParam BigDecimal amount, @RequestParam LocalDate bookedOn) {
		ledger.book(id, amount, bookedOn);
		return "redirect:/accounts/" + id;
	}

}
