package com.lexiprint;

import com.lexiprint.dao.CategoryDao;
import com.lexiprint.dao.Db;
import com.lexiprint.dao.ProfileDao;
import com.lexiprint.dao.TypoDao;
import com.lexiprint.dao.WordDao;
import com.lexiprint.seed.SeedImporter;
import com.lexiprint.service.DictionaryService;
import com.lexiprint.service.FingerprintService;
import com.lexiprint.service.LiveLookup;
import com.lexiprint.service.SuggestionService;
import com.lexiprint.web.ApiServlet;
import com.lexiprint.web.CategoryServlet;
import com.lexiprint.web.FavoriteServlet;
import com.lexiprint.web.FingerprintServlet;
import com.lexiprint.web.LabServlet;
import com.lexiprint.web.PrefixServlet;
import com.lexiprint.web.ProfileServlet;
import com.lexiprint.web.SearchServlet;
import com.lexiprint.web.WordServlet;
import org.apache.catalina.Context;
import org.apache.catalina.Wrapper;
import org.apache.catalina.servlets.DefaultServlet;
import org.apache.catalina.startup.Tomcat;

import java.io.File;
import java.nio.file.Path;
import java.util.Properties;
import java.util.regex.Pattern;

/** Loads the dictionary into memory, then starts the embedded Tomcat server. */
public class App {
    public static void main(String[] args) throws Exception {
        Properties config = Db.loadConfig();
        Db db = new Db(config);
        WordDao wordDao = new WordDao(db);
        DictionaryService dictionary = new DictionaryService(wordDao);
        dictionary.load(wordDao.loadAll());
        Pattern blocked = SeedImporter.blockedPattern(SeedImporter.lines(Path.of("data/blocked_stems.txt")));
        dictionary.loadWordList(SeedImporter.lines(Path.of("data/enable1.txt")), blocked);
        ProfileDao profiles = new ProfileDao(db);

        int port = Integer.parseInt(config.getProperty("server.port", "8080"));
        Tomcat tomcat = new Tomcat();
        tomcat.setBaseDir(new File("target/tomcat").getAbsolutePath());
        tomcat.setPort(port);
        tomcat.getConnector().setProperty("address", "127.0.0.1");   // no login, so this computer only

        Context context = tomcat.addContext("", new File("src/main/webapp").getAbsolutePath());
        // Static files (HTML, CSS, JS) are served by Tomcat's own DefaultServlet.
        Tomcat.addDefaultMimeTypeMappings(context);
        Wrapper files = Tomcat.addServlet(context, "files", new DefaultServlet());
        files.addInitParameter("fileEncoding", "UTF-8");
        context.addServletMappingDecoded("/", "files");
        context.addWelcomeFile("index.html");

        FingerprintService fingerprints = new FingerprintService(new TypoDao(db), dictionary);
        add(context, "/api/search", new SearchServlet(dictionary, new SuggestionService(dictionary), fingerprints,
                new LiveLookup(dictionary, new SeedImporter(blocked))));
        add(context, "/api/fingerprint", new FingerprintServlet(fingerprints, profiles));
        add(context, "/api/lab", new LabServlet(dictionary));
        add(context, "/api/prefix", new PrefixServlet(dictionary));
        add(context, "/api/words/*", new WordServlet(dictionary));
        add(context, "/api/categories", new CategoryServlet(new CategoryDao(db), dictionary));
        add(context, "/api/profiles", new ProfileServlet(profiles));
        add(context, "/api/favorites", new FavoriteServlet(profiles, dictionary));

        tomcat.start();
        System.out.println("Loaded " + dictionary.size() + " words with meanings, plus the English word list. "
                + "Open http://localhost:" + port);
        tomcat.getServer().await();
    }

    private static void add(Context context, String path, ApiServlet servlet) {
        String name = servlet.getClass().getSimpleName();
        Tomcat.addServlet(context, name, servlet);
        context.addServletMappingDecoded(path, name);
    }
}
