package fr.mountain;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.LoggerFactory;

/** The two configuration files: rules of the world on the server, looks of it on the client. */
final class Settings {
    /** config/mountain-server.json; what the riders' clients need of it is sent to them when they join. */
    static final class Server {
        /** Own weather of the mountain dimension, with its forecast. */
        boolean mountainWeather = true;
        /** Everybody finds the booklet in their bag the first time. */
        boolean guideAtStart = true;
        /** Everybody holding a weather tablet may change the weather of a zone; otherwise operators only. */
        boolean sharedWeather = true;
        /** Snow that changes with the weather, the hour and the skiers. */
        boolean livingSnow = true;
        /** The resorts groom their runs every night. */
        boolean nightGrooming = true;
        boolean avalanches = true;
        /** Legs that tire, and bindings that open in the big falls. */
        boolean fatigue = true, bindings = true;
        /** The gates of the lifts ask for a valid pass. */
        boolean passes = false;
        /** Wear, breakdowns, inspections and evacuations of the lifts. */
        boolean breakdowns = false;
        /** Machines run on fuel. */
        boolean fuel = true;
        /** Only the owner and the staff of a lift change its settings. */
        boolean ownership = true;
        /** Everybody may run the lifts of the generated resorts; otherwise operators only. */
        boolean sharedResorts = true;
    }

    /** config/mountain-client.json */
    static final class Client {
        /** Everything below at its lightest, for modest machines. */
        boolean modest = false;
        /** Distance in blocks up to which the vehicles of the lifts are drawn, and those with all their details. */
        int liftDistance = 260, liftDetail = 80;
        boolean swing = true, snowOnVehicles = true, nightLights = true;
        boolean fog = true, seaOfClouds = true, windParticles = true;
        /** The best run of a course rides beside the player. */
        boolean ghosts = true;
        /** Share of the particles thrown up by skis and machines, in percent. */
        int particles = 100;

        int vehicles() {
            return modest ? Math.min(120, liftDistance) : liftDistance;
        }

        int detail() {
            return modest ? Math.min(28, liftDetail) : liftDetail;
        }

        double spray() {
            return modest ? .25 : particles / 100.0;
        }
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    static Server server = new Server();
    static Client client = new Client();
    /** Rules in force where the local player is: the server's own, or those it sent. */
    static Server rules = server;

    private Settings() {
    }

    static void loadServer() {
        server = load("mountain-server.json", Server.class, new Server());
        rules = server;
    }

    static void loadClient() {
        client = load("mountain-client.json", Client.class, new Client());
    }

    static void saveClient() {
        try {
            Files.writeString(net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get().resolve("mountain-client.json"), GSON.toJson(client));
        } catch (IOException e) {
            LoggerFactory.getLogger("mountain").warn("Cannot write the client settings: {}", e.getMessage());
        }
    }

    static String encode() {
        return GSON.toJson(server);
    }

    static Server decode(String s) {
        try {
            Server r = GSON.fromJson(s, Server.class);
            return r == null ? new Server() : r;
        } catch (JsonSyntaxException e) {
            return new Server();
        }
    }

    /** Reads a file, and writes it back so that settings added since are in it. */
    private static <C> C load(String name, Class<C> type, C standard) {
        Path file = net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get().resolve(name);
        C c = standard;
        try {
            if (Files.isRegularFile(file)) {
                C read = GSON.fromJson(Files.readString(file), type);
                c = read == null ? standard : read;
            }
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(c));
        } catch (IOException | JsonSyntaxException e) {
            // A file with a mistake in it is left as it is, for its owner to mend.
            LoggerFactory.getLogger("mountain").warn("Cannot use {}: {}", name, e.getMessage());
        }
        return c;
    }
}
