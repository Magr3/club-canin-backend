package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.Dog;
import org.mns.clubcaninbackend.model.Member;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DogDao extends JpaRepository<Dog, Integer> {

    List<Dog> findByOwner(Member owner);
}
