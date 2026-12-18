package br.com.acessibilidadenobairro.assessment;

import br.com.acessibilidadenobairro.place.Place;
import br.com.acessibilidadenobairro.user.AppUser;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface AssessmentRepository extends JpaRepository<Assessment, Long> {


    boolean existsByUserAndPlace( AppUser user, Place place);

    @Query("select new br.com.acessibilidadenobairro.assessment.AnswerCount(a.entrance, count(a)) " +
            "from Assessment a where a.place.id = :placeId group by a.entrance")
    List<AnswerCount> countEntranceByPlaceId(Long placeId);

    @Query("select new br.com.acessibilidadenobairro.assessment.AnswerCount(a.restroom, count(a)) " +
            "from Assessment a where a.place.id = :placeId group by a.restroom")
    List<AnswerCount> countRestroomByPlaceId(Long placeId);

    @Query("select new br.com.acessibilidadenobairro.assessment.AnswerCount(a.circulation, count(a)) " +
            "from Assessment a where a.place.id = :placeId group by a.circulation")
    List<AnswerCount> countCirculationByPlaceId(Long placeId);

    List<Assessment> findByPlaceIdOrderByVisitDateDescIdDesc(Long placeId, Limit limit);
}
