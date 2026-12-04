package edu.erp.faculty;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.junit.jupiter.api.Assertions.*;

class RemotePhotoStoreTest {
    @Test void uploadsReadsAndCleansUpPrivateObject(@TempDir Path directory) throws Exception {
        var png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(8,8,BufferedImage.TYPE_INT_RGB), "png", png);
        var calls = new ArrayList<String>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/storage/v1/object/", request -> {
            calls.add(request.getRequestMethod() + " " + request.getRequestURI().getPath());
            if (!"Bearer test".equals(request.getRequestHeaders().getFirst("Authorization"))) {
                request.sendResponseHeaders(403, -1);
            } else {
                request.getRequestBody().readAllBytes();
                byte[] body = png.toByteArray();
                request.sendResponseHeaders(200, body.length);
                request.getResponseBody().write(body);
            }
            request.close();
        });
        server.start();
        TransactionSynchronizationManager.initSynchronization();
        try {
            var store = new PhotoStore(directory.toString(), "http://127.0.0.1:" + server.getAddress().getPort(), "test");
            var name = store.save(new MockMultipartFile("photo", "test.png", "image/png", png.toByteArray()));
            assertArrayEquals(png.toByteArray(), store.read(name).getContentAsByteArray());
            for (var callback : TransactionSynchronizationManager.getSynchronizations())
                callback.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
            assertEquals(List.of("POST /storage/v1/object/faculty-photos/" + name,
                    "GET /storage/v1/object/authenticated/faculty-photos/" + name,
                    "DELETE /storage/v1/object/faculty-photos/" + name), calls);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
            server.stop(0);
        }
    }
}
