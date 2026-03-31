package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.Course;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseDao extends JpaRepository<Course, Integer> {
}
