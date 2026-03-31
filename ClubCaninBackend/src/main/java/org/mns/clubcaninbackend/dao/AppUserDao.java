package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserDao extends JpaRepository<AppUser, Integer> {
}
