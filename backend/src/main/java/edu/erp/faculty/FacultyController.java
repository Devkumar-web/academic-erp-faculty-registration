package edu.erp.faculty;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
class FacultyController {
    private final CatalogRepository catalog;
    private final RegistrationService registration;
    private final PhotoStore photos;
    private final JdbcClient db;
    FacultyController(CatalogRepository catalog, RegistrationService registration, PhotoStore photos, JdbcClient db) {
        this.catalog = catalog;
        this.registration = registration;
        this.photos = photos;
        this.db = db;
    }

    @GetMapping("/session")
    Map<String, Object> session(Authentication auth, CsrfToken token) {
        boolean signedIn = auth != null;
        boolean admin = signedIn && auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return Map.of("email", signedIn ? auth.getName() : "", "role", admin ? "ADMIN" : signedIn ? "USER" : "GUEST",
                "csrf", token.getToken(), "csrfHeader", token.getHeaderName());
    }

    @GetMapping("/catalog")
    CatalogRepository.Catalog catalog() { return catalog.catalog(); }

    record FacultyRecord(long employeeId, String name, String email, String title,
                         String department, String courses) {}

    @GetMapping("/faculty")
    List<FacultyRecord> registeredFaculty() {
        return db.sql("""
                SELECT e.employee_id, concat_ws(' ', e.first_name, e.last_name) AS name,
                       e.email, e.title, d.name AS department,
                       coalesce(string_agg(c.course_code, ', ' ORDER BY c.course_code), '') AS courses
                FROM employees e
                JOIN departments d ON d.department_id = e.department
                LEFT JOIN faculty_courses f ON f.faculty = e.employee_id
                LEFT JOIN courses c ON c.course_id = f.course_id
                GROUP BY e.employee_id, d.name
                ORDER BY e.employee_id DESC
                """).query(FacultyRecord.class).list();
    }

    @PostMapping(value="/faculty", consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    RegistrationService.Receipt register(@Valid @RequestPart RegistrationService.Details details,
                                         @RequestPart MultipartFile photo) throws IOException {
        return registration.register(details, photo);
    }

    @GetMapping("/faculty/{id}/photo")
    ResponseEntity<Resource> photo(@PathVariable long id) {
        var name = db.sql("SELECT photograph_path FROM employees WHERE employee_id=?").param(id)
                .query(String.class).optional().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown employee."));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(
                name.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG).body(photos.read(name));
    }
}
