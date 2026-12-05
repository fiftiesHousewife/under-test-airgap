package example.hr;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
class HrController {

	private final Employees employees;

	private final Departments departments;

	private final Jobs jobs;

	private final Raises raises;

	HrController(Employees employees, Departments departments, Jobs jobs, Raises raises) {
		this.employees = employees;
		this.departments = departments;
		this.jobs = jobs;
		this.raises = raises;
	}

	@GetMapping("/")
	String departments(Model model) {
		model.addAttribute("departments", departments.findAll(Sort.by("name")));
		model.addAttribute("jobs", jobs.findAll(Sort.by("id")));
		return "departments";
	}

	@GetMapping("/departments/{id}/employees")
	String employees(@PathVariable Integer id, @RequestParam(defaultValue = "0") int page, Model model) {
		model.addAttribute("department", departments.findById(id).orElseThrow());
		model.addAttribute("employees", employees.findByDepartmentId(id, PageRequest.of(page, 2, Sort.by("lastName"))));
		return "employees";
	}

	@GetMapping("/employees/search")
	String search(@RequestParam(defaultValue = "") String name, Model model) {
		model.addAttribute("found", employees.findByLastNameStarting(name));
		return "search";
	}

	@GetMapping("/reports/salaries")
	String salaries(Model model) {
		model.addAttribute("rows", employees.salariesByDepartment());
		return "salaries";
	}

	@GetMapping("/reports/raises")
	String raises(@RequestParam int percent, Model model) {
		model.addAttribute("rows", raises.by(percent));
		return "salaries";
	}

	@PostMapping("/employees")
	String hire(@RequestParam String lastName, @RequestParam String email, @RequestParam Integer departmentId,
			@RequestParam String jobId, @RequestParam(required = false) BigDecimal salary) {
		Employee employee = new Employee();
		employee.setLastName(lastName);
		employee.setEmail(email);
		employee.setHireDate(LocalDate.of(2026, 1, 5));
		employee.setDepartment(departments.findById(departmentId).orElseThrow());
		employee.setJob(jobs.findById(jobId).orElseThrow());
		employee.setSalary(salary);
		employees.save(employee);
		return "redirect:/departments/" + departmentId + "/employees";
	}

}
