package org.mns.clubcaninbackend.dao;

/** Numero di prenotazioni CONFIRMED per corso (risultato della query di conteggio). */
public interface CourseConfirmedCount {
    Integer getCourseId();

    long getConfirmedCount();
}
