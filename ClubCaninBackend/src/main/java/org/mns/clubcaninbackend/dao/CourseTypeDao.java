package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.CourseType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseTypeDao extends JpaRepository<CourseType, Integer> {
}
