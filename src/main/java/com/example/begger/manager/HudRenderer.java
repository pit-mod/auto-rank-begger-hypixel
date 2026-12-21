package com.example.begger.manager;

import com.example.begger.RankBegger;
import com.example.begger.context.BeggerContext;
import com.example.begger.system.impl.RankBeggerModule;
import net.minecraftforge.client.event.RenderGameOverlayEvent;

/**
 * Renders the HUD overlay with a high-fidelity modern dashboard aesthetic.
 */
public class HudRenderer {

    private final BeggerContext ctx;

    public HudRenderer(BeggerContext ctx) {
        this.ctx = ctx;
    }

    public void render(RenderGameOverlayEvent.Post event,boolean pending) {
        if (event.type != RenderGameOverlayEvent.ElementType.TEXT) return;
        RankBeggerModule mod = RankBegger.moduleManager.getModuleByClass(RankBeggerModule.class);
        if (mod == null || !mod.toggled || !mod.showHud.isEnabled()) return;


        String design = mod.hudDesign.getSelected();
        if (design.equalsIgnoreCase("Nebula")) {
            nebula.render(ctx,mod,pending);
        } else if (design.equalsIgnoreCase("Taunahi")) {
            taunahi.render(ctx,mod,pending);
        } else if (design.equalsIgnoreCase("Polar")) {
            polar.render(ctx,mod,pending);
        } else if (design.equalsIgnoreCase("Polinex")) {
            polinex.render(ctx,mod,pending);
        } else if (design.equalsIgnoreCase("Wielix")) {
            wielix.render(ctx,mod,pending);
        }
    }



    private final NebulaHud nebula=new NebulaHud();
    private final TaunahiHud taunahi=new TaunahiHud();
    private final PolarHud polar=new PolarHud();
    private final PolinexHud polinex=new PolinexHud();
    private final WielixHud wielix=new WielixHud();
}

