package br.com.acessibilidadenobairro.place;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface PlaceRepository extends JpaRepository<Place, Long> {


    @Query("select p from Place p " +
            "where (:category is null or p.category = :category) " +
            "and (:entrance = false or coalesce(" +
            "(select case " +
            "when m.entrance = YES then 1.0 " +
            "when m.entrance = PARTIAL then 0.5 " +
            "when m.entrance = NO then 0.0 " +
            "else null end " +
            "from Assessment m where m.place = p and m.user.id = :userId), " +
            "(select avg(case " +
            "when a.entrance = YES then 1.0 " +
            "when a.entrance = PARTIAL then 0.5 " +
            "when a.entrance = NO then 0.0 " +
            "else null end) " +
            "from Assessment a where a.place = p)) > 0.5) " +
            "and (:restroom = false or coalesce(" +
            "(select case " +
            "when m.restroom = YES then 1.0 " +
            "when m.restroom = PARTIAL then 0.5 " +
            "when m.restroom = NO then 0.0 " +
            "else null end " +
            "from Assessment m where m.place = p and m.user.id = :userId), " +
            "(select avg(case " +
            "when a.restroom = YES then 1.0 " +
            "when a.restroom = PARTIAL then 0.5 " +
            "when a.restroom = NO then 0.0 " +
            "else null end) " +
            "from Assessment a where a.place = p)) > 0.5) " +
            "and (:circulation = false or coalesce(" +
            "(select case " +
            "when m.circulation = YES then 1.0 " +
            "when m.circulation = PARTIAL then 0.5 " +
            "when m.circulation = NO then 0.0 " +
            "else null end " +
            "from Assessment m where m.place = p and m.user.id = :userId), " +
            "(select avg(case " +
            "when a.circulation = YES then 1.0 " +
            "when a.circulation = PARTIAL then 0.5 " +
            "when a.circulation = NO then 0.0 " +
            "else null end) " +
            "from Assessment a where a.place = p)) > 0.5) " +
            "order by p.id")
    List<Place> findByFilter(PlaceCategory category, boolean entrance, boolean restroom, boolean circulation, Long userId, Limit limit);

}
