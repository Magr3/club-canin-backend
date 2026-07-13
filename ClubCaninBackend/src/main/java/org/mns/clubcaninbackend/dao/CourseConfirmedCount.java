package org.mns.clubcaninbackend.dao;

/**
 * Projection Spring Data: numero di prenotazioni CONFIRMED per corso.
 * Usata per calcolare i posti liberi del catalogo con una sola query aggregata (no N+1).
 */
public interface CourseConfirmedCount {
    Integer getCourseId();

    long getConfirmedCount();
}
