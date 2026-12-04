package edu.erp.faculty;

import java.time.LocalTime;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class CatalogRepository {
    record Department(int id, String name) {}
    record Meeting(int courseId, int day, LocalTime startTime, LocalTime endTime, String room, String building) {
        boolean overlaps(Meeting other) {
            return day == other.day && startTime.isBefore(other.endTime) && other.startTime.isBefore(endTime);
        }
    }
    record CourseRow(int id, String code, String name) {}
    record Course(int id, String code, String name, List<Meeting> meetings) {}
    record Catalog(List<Department> departments, List<Course> courses) {}

    private final JdbcClient db;
    CatalogRepository(JdbcClient db) { this.db = db; }

    Catalog catalog() {
        var departments = db.sql("SELECT department_id AS id, name FROM departments ORDER BY name")
                .query(Department.class).list();
        var meetings = db.sql("""
                SELECT course_id, day, start_time, end_time, room, building FROM course_schedule
                ORDER BY day, start_time
                """).query(Meeting.class).list().stream().collect(Collectors.groupingBy(Meeting::courseId));
        var courses = db.sql("SELECT course_id AS id, course_code AS code, name FROM courses ORDER BY course_code")
                .query(CourseRow.class).list().stream()
                .map(c -> new Course(c.id(), c.code(), c.name(), meetings.getOrDefault(c.id(), List.of())))
                .toList();
        return new Catalog(departments, courses);
    }
}
