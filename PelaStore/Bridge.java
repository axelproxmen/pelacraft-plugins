package uy.pelacraft;

import com.google.gson.Gson;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.function.Predicate;

final class Bridge implements AutoCloseable {
    private static final Set<String> ALLOWED = Set.of("zorro","mago","amatista","dragon","bosque","destello",
        "tag","nombre","chat","prefijo","aurora","luciernagas");
    private final Gson gson = new Gson();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4))
        .followRedirects(HttpClient.Redirect.NEVER).build();
    private final URI base;
    private final String bearer;
    private final Path receipts;

    Bridge(String endpoint, String secret, Path dir) {
        if (endpoint == null || !endpoint.matches("http://127[.]0[.]0[.]1:[0-9]{1,5}"))
            throw new IllegalArgumentException("Solo se admite el laboratorio local");
        UUID.fromString(secret);
        base = URI.create(endpoint + "/api/store/bridge/");
        bearer = "Bearer " + secret;
        receipts = dir.resolve("simulated");
    }

    private record Link(String code) {}
    record Job(UUID uuid, UUID order_id, String sku, UUID lease, boolean simulation) {}
    private record Result(Job job) {}
    private record Ack(String state) {}
    private record Health(boolean simulation, int protocol, boolean paused, Boolean fixtures) {}

    String health() throws Exception {
        Health result=call("health",Map.of(),Health.class);
        if (!result.simulation() || result.protocol()!=1 || !Boolean.FALSE.equals(result.fixtures()))
            throw new IOException("Laboratorio incorrecto");
        return result.paused() ? "En pausa" : "Conectado";
    }

    <T> T call(String path, Object payload, Class<T> type) throws IOException, InterruptedException {
        var req = HttpRequest.newBuilder(base.resolve(path)).timeout(Duration.ofSeconds(6))
            .header("Authorization",bearer).header("Content-Type","application/json")
            .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(payload))).build();
        var response = http.send(req,HttpResponse.BodyHandlers.ofString());
        if (response.statusCode()!=200 || response.body().length()>4096)
            throw new IOException("Respuesta inválida del laboratorio");
        return gson.fromJson(response.body(),type);
    }

    String code(UUID id,String name,boolean bedrock) throws Exception {
        var answer=call("code",Map.of("uuid",id,"name",name,"edition",bedrock?"Bedrock":"Java"),Link.class);
        if (answer.code()==null || !answer.code().matches("[A-Z2-9]{10}")) throw new IOException();
        return answer.code();
    }

    // No hay comandos, inventarios ni permisos. La existencia del comprobante ES la simulación.
    boolean process(List<UUID> online, Predicate<UUID> connected) throws Exception {
        if(online.isEmpty()) return false;
        Job job=call("take",Map.of("online",online),Result.class).job();
        if(job==null) return false;
        if(!job.simulation() || job.order_id()==null || job.lease()==null || !online.contains(job.uuid())
            || !ALLOWED.contains(job.sku())) throw new IOException("Trabajo rechazado");
        boolean ready=connected.test(job.uuid());
        if (ready) {
            Path dir=Files.createDirectories(receipts.resolve(job.uuid().toString()));
            Path file=dir.resolve(job.order_id()+"-"+job.sku()+".sim");
            try { Files.createFile(file); }
            catch(FileAlreadyExistsException duplicate) {
                if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)) throw duplicate;
            }
        }
        Ack ack=call("ack",Map.of("lease",job.lease(),"ok",ready),Ack.class);
        return ready && "applied".equals(ack.state());
    }

    public void close() { http.shutdownNow(); }
}
