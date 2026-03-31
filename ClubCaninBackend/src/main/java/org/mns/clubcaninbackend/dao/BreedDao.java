package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.Breed;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BreedDao extends JpaRepository<Breed, Integer> {
}
