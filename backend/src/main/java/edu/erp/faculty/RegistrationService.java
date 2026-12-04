package edu.erp.faculty;

import java.io.IOException;
import java.util.*;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
class RegistrationService {
    record Details(@NotBlank @Size(max=80) String firstName, @NotBlank @Size(max=80) String lastName,
                   @NotBlank @Size(max=254) @Email String email, @NotBlank @Size(max=80) String title,
                   @NotNull @Positive Integer departmentId,
                   @NotEmpty @Size(max=100) List<@NotNull @Positive Integer> courseIds) {}
    record Receipt(long employeeId, String name, List<String> courseCodes) {}
    private final CatalogRepository catalogRepository;
    private final JdbcClient db;
    private final PhotoStore photos;

    RegistrationService(CatalogRepository catalogRepository, JdbcClient db, PhotoStore photos) {
        this.catalogRepository = catalogRepository;
        this.db = db;
        this.photos = photos;
    }

    @Transactional
    public Receipt register(Details details, MultipartFile photo) throws IOException {
        var catalog = catalogRepository.catalog();
        if (catalog.departments().stream().noneMatch(d -> d.id() == details.departmentId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select a department in the catalogue.");
        }
        var chosen = catalog.courses().stream().filter(c -> details.courseIds().contains(c.id())).toList();
        if (chosen.size() != details.courseIds().size() || chosen.stream().anyMatch(c -> c.meetings().isEmpty())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select distinct, scheduled courses from the catalogue.");
        }
        for (int i = 0; i < chosen.size(); i++) {
            var left = chosen.get(i);
            for (var right : chosen.subList(i + 1, chosen.size())) {
                if (left.meetings().stream().anyMatch(a -> right.meetings().stream().anyMatch(a::overlaps))) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, left.code() + " overlaps " + right.code() + ".");
                }
            }
        }

        String filename;
        try { filename = photos.save(photo); }
        catch (IOException ex) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Photograph storage is unavailable.", ex); }
        var id = db.sql("""
                INSERT INTO employees(first_name,last_name,email,title,department,photograph_path)
                VALUES (?,?,?,?,?,?) RETURNING employee_id
                """).params(details.firstName().strip(), details.lastName().strip(),
                        details.email().strip().toLowerCase(Locale.ROOT), details.title().strip(),
                        details.departmentId(), filename).query(Long.class).single();
        for (var course : chosen) {
            db.sql("INSERT INTO faculty_courses(faculty,course_id) VALUES (?,?)").params(id, course.id()).update();
        }
        return new Receipt(id, details.firstName().strip() + " " + details.lastName().strip(),
                chosen.stream().map(CatalogRepository.Course::code).toList());
    }
}
