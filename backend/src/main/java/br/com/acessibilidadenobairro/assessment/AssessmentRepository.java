package br.com.acessibilidadenobairro.assessment;

import br.com.acessibilidadenobairro.place.Place;
import br.com.acessibilidadenobairro.user.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssessmentRepository extends JpaRepository<Assessment, Long> {


    boolean existsByUserAndPlace( AppUser user, Place place);
}
