package example.hr;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "departments")
public class Department {

	@Id
	@Column(name = "department_id")
	private Integer id;

	@Column(name = "department_name")
	private String name;

	public Integer getId() {
		return id;
	}

	public String getName() {
		return name;
	}

}
