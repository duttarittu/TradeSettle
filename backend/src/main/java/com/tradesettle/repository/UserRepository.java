package com.tradesettle.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tradesettle.entity.User;

public interface UserRepository extends JpaRepository<User, Long> {
}
