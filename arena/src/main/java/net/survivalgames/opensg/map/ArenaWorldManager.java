package net.survivalgames.opensg.map;

import net.survivalgames.opensg.SGPlugin;
import org.bukkit.*;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.UUID;

/** Templates are never loaded by Bukkit. Each session has its own disposable world. */
public final class ArenaWorldManager {
    private final SGPlugin plugin;
    private final Path root;
    private World active;
    public ArenaWorldManager(SGPlugin plugin) {
        this.plugin=plugin;
        root=Bukkit.getWorldContainer().toPath().toAbsolutePath().normalize().resolve("sg-runtime");
        try { Files.createDirectories(root); if(Files.isSymbolicLink(root)) throw new IOException("Runtime symlink");
            try(DirectoryStream<Path> dirs=Files.newDirectoryStream(root,"arena-*")) {
                for(Path p:dirs) if(owned(p) && Bukkit.getWorld("sg-runtime/"+p.getFileName())==null) delete(p);
            }
        } catch(IOException e) { throw new IllegalStateException("Cannot initialize arena storage",e); }
    }
    private boolean owned(Path p) { return root.equals(p.getParent()) && p.getFileName().toString().matches("arena-[0-9a-f-]{36}"); }
    public Path copy(Path source) throws IOException {
        Path dest=root.resolve("arena-"+UUID.randomUUID());
        try {
            Files.walkFileTree(source,new SimpleFileVisitor<Path>() {
                @Override public FileVisitResult preVisitDirectory(Path d,BasicFileAttributes a)throws IOException {
                    Files.createDirectory(dest.resolve(source.relativize(d))); return FileVisitResult.CONTINUE;
                }
                @Override public FileVisitResult visitFile(Path f,BasicFileAttributes a)throws IOException {
                    if(a.isSymbolicLink()) throw new IOException("Symlink in arena: "+f);
                    String n=f.getFileName().toString();
                    if(!n.equals("uid.dat")&&!n.equals("session.lock")) Files.copy(f,dest.resolve(source.relativize(f)));
                    return FileVisitResult.CONTINUE;
                }
            }); return dest;
        } catch(IOException|RuntimeException e) { try { delete(dest); } catch(IOException ignored) {} throw e; }
    }
    public World activate(Path dest) {
        if(active!=null || !owned(dest)) throw new IllegalStateException("Runtime arena already active or invalid path");
        final String name="sg-runtime/"+dest.getFileName();
        // PandaSpigot fires WorldInitEvent before checking keepSpawnInMemory.
        org.bukkit.event.Listener init = new org.bukkit.event.Listener() {
            @org.bukkit.event.EventHandler(priority=org.bukkit.event.EventPriority.HIGHEST)
            public void onInit(org.bukkit.event.world.WorldInitEvent event) {
                if(name.equals(event.getWorld().getName())) event.getWorld().setKeepSpawnInMemory(false);
            }
        };
        Bukkit.getPluginManager().registerEvents(init,plugin);
        try { active=Bukkit.createWorld(new WorldCreator(name)); }
        finally { org.bukkit.event.HandlerList.unregisterAll(init); }
        if(active==null) throw new IllegalStateException("Could not load arena");
        for(Chunk chunk:active.getLoadedChunks()) net.survivalgames.opensg.editor.MapEditor.convertChunk(chunk);
        active.setAutoSave(false); active.setGameRuleValue("keepInventory", "false"); active.setGameRuleValue("doFireTick", "true"); return active;
    }
    public World getActive(){return active;}
    public boolean release() {
        if(active==null)return true;
        Path p=active.getWorldFolder().toPath().toAbsolutePath().normalize();
        if(!owned(p)||!active.getPlayers().isEmpty()||!Bukkit.unloadWorld(active,false)) {plugin.getLogger().warning("Arena unload refused; retaining runtime world");return false;}
        active=null;
        if(plugin.isEnabled()) Bukkit.getScheduler().runTaskAsynchronously(plugin,()->discard(p)); else discard(p);
        return true;
    }
    public void discard(Path p) { try {delete(p);} catch(IOException e){plugin.getLogger().warning("Runtime cleanup failed: "+e);}}
    private void delete(Path p)throws IOException {
        if(!owned(p))throw new IOException("Refusing to delete outside runtime");
        if(!Files.exists(p,LinkOption.NOFOLLOW_LINKS))return;
        Files.walkFileTree(p,new SimpleFileVisitor<Path>(){
            @Override public FileVisitResult visitFile(Path f,BasicFileAttributes a)throws IOException{Files.delete(f);return FileVisitResult.CONTINUE;}
            @Override public FileVisitResult postVisitDirectory(Path d,IOException e)throws IOException{if(e!=null)throw e;Files.delete(d);return FileVisitResult.CONTINUE;}
        });
    }
}
