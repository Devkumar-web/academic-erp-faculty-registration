package edu.erp.faculty;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.ByteArrayOutputStream;
import org.springframework.core.io.*;
import org.springframework.http.MediaType;
import org.springframework.web.client.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Component
class PhotoStore {
    private final Path directory;

    private final RestClient storage;
    private static final String OBJECT = "/object/faculty-photos/{name}";

    PhotoStore(@Value("${app.photo-directory}") String directory,
               @Value("${SUPABASE_URL:}") String projectUrl,
               @Value("${SUPABASE_SERVICE_ROLE_KEY:}") String key) throws IOException {
        if (projectUrl.isBlank() != key.isBlank())
            throw new IllegalArgumentException("Both Supabase storage settings are required");
        this.storage = projectUrl.isBlank() ? null : RestClient.builder()
                .baseUrl(projectUrl.replaceAll("/+$", "") + "/storage/v1")
                .defaultHeader("apikey", key).defaultHeader("Authorization", "Bearer " + key).build();
        this.directory = Files.createDirectories(Path.of(directory).toAbsolutePath());
    }

    private ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Choose a valid JPEG or PNG up to 2 MiB and 4096 pixels per side.");
    }

    String save(MultipartFile upload) throws IOException {
        if (upload == null || upload.isEmpty() || upload.getSize() > 2 * 1024 * 1024) throw invalid();
        BufferedImage image;
        String format;
        try (var raw = upload.getInputStream(); var input = ImageIO.createImageInputStream(raw)) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw invalid();
            var reader = readers.next();
            try {
                reader.setInput(input);
                format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!Set.of("png", "jpeg").contains(format) || reader.getWidth(0) > 4096 ||
                        reader.getHeight(0) > 4096) throw invalid();
                image = reader.read(0);
            } finally { reader.dispose(); }
        } catch (IOException | IllegalArgumentException ex) { throw invalid(); }

        String filename = UUID.randomUUID() + "." + format;
        Path target = directory.resolve(filename);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    try {
                        if (storage == null) Files.deleteIfExists(target);
                        else storage.delete().uri(OBJECT, filename).retrieve().toBodilessEntity();
                    }
                    catch (IOException | RestClientException ex) { LoggerFactory.getLogger(PhotoStore.class).error("Photo cleanup failed", ex); }
                }
            }
        });
        if (storage != null) {
            var data = new ByteArrayOutputStream();
            if (!ImageIO.write(image, format, data)) throw new IOException("Image encoder unavailable");
            try {
                storage.post().uri(OBJECT, filename).contentType(MediaType.parseMediaType("image/" + format))
                        .body(data.toByteArray()).retrieve().toBodilessEntity();
            } catch (RestClientException ex) { throw new IOException("Portrait upload failed", ex); }
            return filename;
        }
        try (var output = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW)) {
            if (!ImageIO.write(image, format, output)) throw new IOException("Image encoder unavailable");
        }
        return filename;
    }

    Resource read(String storedName) {
        if (storage == null) {
            Path path = directory.resolve(storedName);
            if (Files.isRegularFile(path)) return new FileSystemResource(path);
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Photograph unavailable.");
        }
        try {
            byte[] data = storage.get().uri("/object/authenticated/faculty-photos/{name}", storedName)
                    .retrieve().body(byte[].class);
            if (data != null) return new ByteArrayResource(data);
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Photograph unavailable.");
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Photograph unavailable.");
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Photograph storage is unavailable.");
        }
    }
}
