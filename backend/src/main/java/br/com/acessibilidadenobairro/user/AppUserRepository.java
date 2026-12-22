package br.com.acessibilidadenobairro.user;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    // :email is not lowered here: PostgreSQL and Java lower some letters differently, and a second
    // conversion would let more than one spelling find the same account
    @Query("select u from AppUser u where lower(u.email) = :email")
    Optional<AppUser> findByEmail(@Param("email") String email);
}
