package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.Dog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DogDao extends JpaRepository<Dog, Integer> {
}
