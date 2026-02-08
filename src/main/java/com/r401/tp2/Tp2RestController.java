package com.r401.tp2;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.util.ArrayList;
import java.util.Arrays;

@RestController
public class Tp2RestController {

    @GetMapping("/ping")
    public String ping() {
        return "I'm alive";
    }

    @GetMapping("/langues")
    public ArrayList<String> langues() {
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
        return liste;
    }

    @PostMapping("/ajouterLangue")
    public Mono<String> ajouterLangue(@RequestPart("fichierLangue") FilePart filePart, @RequestPart("langue") String langue) {
        String path = "langues/" + langue;
        File directory = new File(path);

        if (!directory.exists()) {
            directory.mkdirs();
        }

        Mono<InputStream> monoInputStream = filePart.content()
                .map(dataBuffer -> dataBuffer.asInputStream(true))
                .reduce(SequenceInputStream::new);

        return monoInputStream.flatMap(is -> {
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
    }

    @GetMapping("/{langue}/anagrammesStrict/{mot}")
    public ArrayList<String> anagrammesStrict(@PathVariable String langue, @PathVariable String mot) {
        ArrayList<String> liste = new ArrayList<>();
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

        return liste;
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
