package org.siddharth.ssp.integration;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.siddharth.ssmp.SiddysSimplePlugin;
import org.siddharth.ssmp.api.SiddyAPI;
public final class SSMPIntegration {
    private SiddyAPI api;
    public boolean connect() {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("SiddysSimplePlugin");

        if (!(plugin instanceof SiddysSimplePlugin ssmp)) {
            return false;
        }

        SiddyAPI siddyAPI = ssmp.getSiddyAPI();
        if (siddyAPI == null || !siddyAPI.isAvailable()) {
            return false;
        }

        api = siddyAPI;
        return true;
    }
    public boolean isConnected() {return api != null && api.isAvailable();}
    public SiddyAPI getAPI() {return isConnected() ? api : null;}
    public void disconnect() {api = null;}
}