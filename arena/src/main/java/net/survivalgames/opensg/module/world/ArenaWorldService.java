package net.survivalgames.opensg.module.world;

import lombok.Getter;
import net.survivalgames.opensg.OpenSG;
import net.survivalgames.opensg.common.BlockUtils;
import net.survivalgames.opensg.module.world.listener.ArenaWorldInitListener;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.UUID;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class ArenaWorldService {

    private final OpenSG plugin;
    private final Path root;

    @Getter
    private World active;

    public ArenaWorldService(OpenSG plugin) {
        this.plugin = plugin;
        this.root = Bukkit.getWorldContainer().toPath().toAbsolutePath().normalize().resolve("sg-runtime");
        try {
            Files.createDirectories(this.root);
            if (Files.isSymbolicLink(this.root)) {
                throw new IOException("Runtime symlink");
            }

            try (DirectoryStream<Path> dirs = Files.newDirectoryStream(this.root, "arena-*")) {
                for (Path p : dirs) {
                    if (owned(p) && Bukkit.getWorld("sg-runtime/" + p.getFileName()) == null) {
                        delete(p);
                    }
                }
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot initialize arena storage", exception);
        }
    }

    private boolean owned(Path p) {
        return this.root.equals(p.getParent()) && p.getFileName().toString().matches("arena-[0-9a-f-]{36}");
    }

    public Path copy(Path source) throws IOException {
        Path dest = this.root.resolve("arena-" + UUID.randomUUID());
        try {
            Files.walkFileTree(source, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes a) throws IOException {
                    Files.createDirectory(dest.resolve(source.relativize(d)));
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path f, BasicFileAttributes a) throws IOException {
                    if (a.isSymbolicLink()) {
                        throw new IOException("Symlink in arena: " + f);
                    }

                    String n = f.getFileName().toString();
                    if (!n.equals("uid.dat") && !n.equals("session.lock")) {
                        Files.copy(f, dest.resolve(source.relativize(f)));
                    }

                    return FileVisitResult.CONTINUE;
                }
            });
            return dest;
        } catch (IOException | RuntimeException exception) {
            try {
                delete(dest);
            } catch (IOException ignored) {
            }
            throw exception;
        }
    }

    public World activate(Path dest) {
        if (this.active != null || !owned(dest)) {
            throw new IllegalStateException("Runtime arena already active or invalid path");
        }

        String name = "sg-runtime/" + dest.getFileName();
        Listener init = new ArenaWorldInitListener(name);
        Bukkit.getPluginManager().registerEvents(init, this.plugin);
        try {
            this.active = Bukkit.createWorld(new WorldCreator(name));
        } finally {
            HandlerList.unregisterAll(init);
        }
        if (this.active == null) {
            throw new IllegalStateException("Could not load arena");
        }

        for (Chunk chunk : this.active.getLoadedChunks()) {
            BlockUtils.convertChunk(chunk);
        }

        this.active.setAutoSave(false);
        this.active.setGameRuleValue("keepInventory", "false");
        this.active.setGameRuleValue("doFireTick", "true");

        return this.active;
    }

    public boolean release() {
        if (this.active == null) {
            return true;
        }

        Path p = this.active.getWorldFolder().toPath().toAbsolutePath().normalize();
        if (!owned(p) || !this.active.getPlayers().isEmpty() || !Bukkit.unloadWorld(this.active, false)) {
            this.plugin.getLogger().warning("Arena unload refused; retaining runtime world");
            return false;
        }

        this.active = null;
        if (this.plugin.isEnabled()) {
            Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> discard(p));
        } else {
            discard(p);
        }

        return true;
    }

    public void discard(Path p) {
        try {
            delete(p);
        } catch (IOException exception) {
            this.plugin.getLogger().warning("Runtime cleanup failed: " + exception);
        }
    }

    private void delete(Path p) throws IOException {
        if (!owned(p)) {
            throw new IOException("Refusing to delete outside runtime");
        }

        if (!Files.exists(p, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }

        Files.walkFileTree(p, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult visitFile(Path f, BasicFileAttributes a) throws IOException {
                Files.delete(f);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path d, IOException e) throws IOException {
                if (e != null) {
                    throw e;
                }

                Files.delete(d);

                return FileVisitResult.CONTINUE;
            }
        });
    }
}
