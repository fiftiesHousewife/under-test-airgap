package example.hr;

import org.springframework.data.jpa.repository.JpaRepository;

interface Jobs extends JpaRepository<Job, String> {
}
