package com.canteen.auth;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByGovtIdCodeIgnoreCase(String govtIdCode);
    boolean existsByGovtIdCodeIgnoreCase(String govtIdCode);
}
