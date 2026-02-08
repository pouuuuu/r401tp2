package com.r401.tp2;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.http.codec.multipart.FormFieldPart;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.util.ArrayList;

@Component
public class Tp2Handler {

    public Mono<ServerResponse> pong(ServerRequest request) {
        return ServerResponse.ok().contentType(MediaType.TEXT_PLAIN)
                .body(BodyInserters.fromValue("I'm alive"));
    }

    public Mono<ServerResponse> langues(ServerRequest request) {

        ArrayList<String> liste = new ArrayList<>();
        File langues = new File("langues");
        if (langues.exists() && langues.isDirectory()) {
            for (File file : langues.listFiles()) {
                if(file.isDirectory()){
                    File json = new File(file, "anagrammes.json");
                    if (json.exists()){
                        liste.add(file.getName());
                    }
                }
            }
        }

        return ServerResponse.ok().contentType(MediaType.APPLICATION_JSON)
                .body(BodyInserters.fromValue(liste));
    }

    public Mono<ServerResponse> ajouterLangue(ServerRequest request) {
        Flux<Object> result = request.multipartData().map(parts -> parts.get("langue") )
                .flatMapMany(Flux::fromIterable)
                .cast(FormFieldPart.class).flatMap(langueField -> {

                    String langue = langueField.value();
                    String path = "langues/" + langue;
                    File directory = new File(path);

                    if (langue.isEmpty()) {
                        return Mono.just("Langue non spécifiée");
                    }

                    if (!directory.exists()) {
                        if(!directory.mkdirs()) {
                            return Mono.just("Erreur lors de la création du dossier");
                        }
                    }

                    return request.multipartData().map(parts ->
                                    parts.get("fichierLangue"))
                            .flatMapMany(Flux::fromIterable)
                            .cast(FilePart.class)
                            .flatMap(fp -> {
                                Mono<InputStream> monoInputStream = fp.content()
                                        .map(dataBuffer -> dataBuffer.asInputStream(true))
                                        .reduce(SequenceInputStream::new);

                                return monoInputStream.flatMap( is -> {
                                    DicoTextToJSON importText = new DicoTextToJSON();
                                    try {
                                        importText.load(is);
                                        is.close();
                                    } catch (IOException e) {
                                        return Mono.error(e);
                                    }
                                    importText.export(path  + "/anagrammes.json");
                                    return Mono.just("le fichier a été converti en JSON");
                                });
                            });
                });
        return ServerResponse.ok().body(result, String.class);
    }

    public Mono<ServerResponse> anagrammesStrict(ServerRequest request) {
        ArrayList<String> liste = new ArrayList<>();

        String langue = request.pathVariable("langue");
        String mot = request.pathVariable("mot");

        File json =  new File("langues/" + langue + "/anagrammes.json");

        if (verifierDossiers(langue).isEmpty()) {
            ObjectMapper mapper = new ObjectMapper();

            try {
                Dico dico = mapper.readValue(json, Dico.class);
                String motNorm = dico.normalize(mot);
                String cle = dico.anagram(motNorm);

                if (dico.getDictionnary().get(cle) != null) {
                    liste.addAll(dico.getDictionnary().get(cle));
                } else {
                    liste.add("Ce mot n'existe pas");
                }

            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        } else {
            liste.add("Cette langue n'existe pas");
        }

        return ServerResponse.ok().contentType(MediaType.APPLICATION_JSON)
                .body(BodyInserters.fromValue(liste));
    }

    public static String verifierDossiers(String langue) {
        String directoryPath = "langues/" + langue;
        File directory = new File(directoryPath);
        if (!directory.exists() || !directory.isDirectory()) {
            return "Le dossier de cette langue n'existe pas";
        }
        File anagrammes = new File(directory, "anagrammes.json");
        if (!anagrammes.exists()) {
            return "Le fichier anagrammes.json pour cette langue n'existe pas";
        }
        return "";
    }
}
