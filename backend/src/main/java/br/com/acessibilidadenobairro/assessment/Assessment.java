package br.com.acessibilidadenobairro.assessment;

import br.com.acessibilidadenobairro.place.Place;
import br.com.acessibilidadenobairro.user.AppUser;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Entity
@Table(name = "assessment")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Assessment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private AppUser user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "place_id")
    private Place place;

    @Enumerated(EnumType.STRING)
    private Answer entrance;

    private String comment;

    private LocalDate visitDate;

    @Enumerated(EnumType.STRING)
    private Answer restroom;

    @Enumerated(EnumType.STRING)
    private Answer circulation;

    public Assessment(AppUser user, Place place, Answer entrance, String comment, LocalDate visitDate, Answer restroom, Answer circulation) {
        this.user = user;
        this.place = place;
        this.entrance = entrance;
        this.comment = comment;
        this.visitDate = visitDate;
        this.restroom = restroom;
        this.circulation = circulation;
    }
}
