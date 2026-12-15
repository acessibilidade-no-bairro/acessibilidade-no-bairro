package br.com.acessibilidadenobairro.user;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    // lower() on both sides matches the unique index uq_app_user_email_lower ON app_user (LOWER(email)).
    // The derived findByEmailIgnoreCase would use upper() instead.
    @Query("select u from AppUser u where lower(u.email) = lower(:email)")
    Optional<AppUser> findByEmail(@Param("email") String email);
}
