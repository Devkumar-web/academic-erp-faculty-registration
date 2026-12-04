package edu.erp.faculty;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;

@SpringBootTest(properties={"GOOGLE_CLIENT_ID=test", "GOOGLE_CLIENT_SECRET=test", "ADMIN_EMAIL=admin@example.org"})
@AutoConfigureMockMvc
class RegistrationIT {
    @TempDir static Path images;
    @DynamicPropertySource static void paths(DynamicPropertyRegistry r) {
        r.add("app.photo-directory", () -> images.toString());
    }
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcClient db;
    static final RequestPostProcessor ADMIN = user("admin@example.org").roles("ADMIN");
    static final RequestPostProcessor USER = user("viewer@example.org").roles("USER");
    String email = UUID.randomUUID()+"@example.org";
    int department;
    @BeforeEach void department() {
        department = db.sql("SELECT department_id FROM departments WHERE name='Computer Science'").query(Integer.class).single();
    }
    int id(String code) {
        return db.sql("SELECT course_id FROM courses WHERE course_code=?").param(code).query(Integer.class).single();
    }
    byte[] png() throws Exception {
        var out = new ByteArrayOutputStream(); ImageIO.write(new BufferedImage(12,12,BufferedImage.TYPE_INT_RGB),"png",out); return out.toByteArray();
    }
    org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder request(String mail, List<Integer> ids, byte[] image) throws Exception {
        var data = Map.of("firstName","Ananya","lastName","Rao","email",mail,"title","Professor","departmentId",department,"courseIds",ids);
        return multipart("/api/faculty")
                .file(new MockMultipartFile("details","details.json","application/json",json.writeValueAsBytes(data)))
                .file(new MockMultipartFile("photo","portrait.png","image/png",image));
    }
    long photoCount() throws Exception {try(var files=Files.list(images)){return files.count();}}

    @Test void registersAdjacentCoursesAndStoresOnlyAPath() throws Exception {
        var result=mvc.perform(request(email,List.of(id("CS501"),id("CS504")),png()).with(ADMIN).with(csrf()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.courseCodes.length()").value(2)).andReturn();
        long employee=json.readTree(result.getResponse().getContentAsByteArray()).get("employeeId").asLong();
        assertEquals(2,db.sql("SELECT count(*) FROM faculty_courses WHERE faculty=?").param(employee).query(Integer.class).single());
        String path=db.sql("SELECT photograph_path FROM employees WHERE employee_id=?").param(employee).query(String.class).single();
        assertTrue(Files.isRegularFile(images.resolve(path)));
        mvc.perform(get("/api/faculty/"+employee+"/photo").with(ADMIN)).andExpect(status().isOk()).andExpect(content().contentType("image/png"));
        mvc.perform(get("/api/faculty/"+employee+"/photo").with(USER)).andExpect(status().isForbidden());
    }

    @Test void freshAdminSessionCanRetrievePriorRegistration() throws Exception {
        mvc.perform(request(email,List.of(id("CS501")),png()).with(ADMIN).with(csrf()))
                .andExpect(status().isCreated());
        mvc.perform(post("/logout").with(ADMIN).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/faculty").with(user("admin@example.org").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.email == '" + email + "')].courses")
                        .value(org.hamcrest.Matchers.contains("CS501")));
        mvc.perform(get("/api/faculty").with(USER)).andExpect(status().isForbidden());
        mvc.perform(get("/api/faculty")).andExpect(status().isUnauthorized());
    }

    @Test void identicalAndSecondMeetingOverlapRejected() throws Exception {
        for(String other:List.of("MA501","CS503")) {
            mvc.perform(request(email,List.of(id("CS501"),id(other)),png()).with(ADMIN).with(csrf())).andExpect(status().isConflict());
        }
        assertEquals(0,db.sql("SELECT count(*) FROM employees WHERE email=?").param(email).query(Integer.class).single());
    }

    @Test void duplicateEmailRollsBackTheNewPhoto() throws Exception {
        var ids=List.of(id("CS501"));
        mvc.perform(request(email,ids,png()).with(ADMIN).with(csrf())).andExpect(status().isCreated());
        long before=photoCount();
        mvc.perform(request(email.toUpperCase(Locale.ROOT),ids,png()).with(ADMIN).with(csrf())).andExpect(status().isConflict());
        assertEquals(before,photoCount());
    }

    @Test void invalidDataGetsClientErrors() throws Exception {
        for(var ids:List.of(List.<Integer>of(),List.of(999999),List.of(id("CS501"),id("CS501"))))
            mvc.perform(request(email,ids,png()).with(ADMIN).with(csrf())).andExpect(status().isBadRequest());
        var ids=List.of(id("CS501"));
        mvc.perform(request("invalid",ids,png()).with(ADMIN).with(csrf())).andExpect(status().isBadRequest());
        mvc.perform(request(email,ids,new byte[]{1,2,3}).with(ADMIN).with(csrf())).andExpect(status().isBadRequest());
        department=999999;
        mvc.perform(request(email,ids,png()).with(ADMIN).with(csrf())).andExpect(status().isBadRequest());
    }

    @Test void bothRolesCanReadOnlyAdminCanRegisterAndCsrfIsRequired() throws Exception {
        mvc.perform(get("/api/catalog")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/catalog").with(USER)).andExpect(status().isOk()).andExpect(jsonPath("$.courses.length()").value(6));
        mvc.perform(request(email,List.of(id("CS501")),png()).with(USER).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(request(email,List.of(id("CS501")),png()).with(ADMIN)).andExpect(status().isForbidden());
    }
}
