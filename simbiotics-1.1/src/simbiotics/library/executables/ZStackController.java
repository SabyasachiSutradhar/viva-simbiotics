/* Copyright (C) 2016-2017  Jonathan Naylor
School of Computing Science, Newcastle University

This file is part of the Simbiotics simulation platform.

This program is free software: you can redistribute it and/or modify it
under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful, but
WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
more details: http://www.gnu.org/licenses/gpl.html */

package simbiotics.library.executables;

import simbiotics.visualisation.graphics.drawers.Drawer;
import simbiotics.visualisation.graphics.drawers.ZStackDrawer;
import simbiotics.visualisation.graphics.render.GUIFrame;
import simbiotics.plugs.interfaces.iExecutable;

import java.awt.event.KeyEvent;

/**
 * Created by jonny on 07/02/16.
 */
public class ZStackController implements iExecutable<KeyEvent> {

    public ZStackDrawer zstack_drawer;
    public double position_mod;
    public double thickness_mod;

    public ZStackController(){
        position_mod = 0.25;
        thickness_mod = 0.25;
    }

    public ZStackDrawer resolveDrawer(){
        for(Drawer drawer : GUIFrame.getCurrent().drawers_applied){
            if(drawer.getID().equals("Z stack"))
                return (ZStackDrawer)drawer;
        }
        return null;
    }
    @Override
    public void execute(KeyEvent event){
        if(zstack_drawer == null) zstack_drawer = resolveDrawer();
        processKey(event.getKeyChar());
    }

    public void processKey(char key_char){
        switch(key_char){
            case 'i':
                translate(position_mod);
                break;
            case 'o':
                translate(-position_mod);
                break;
            case 'k':
                focus(thickness_mod);
                break;
            case 'l':
                focus(-thickness_mod);
                break;
            case ';':
                renderGridToggle();
                break;
            case 'p':
                renderCubeToggle();
                break;
        }
    }

    public void renderGridToggle(){
        zstack_drawer.renderGridToggle();
    }

    public void renderCubeToggle(){
        zstack_drawer.renderCubeToggle();
    }

    public void translate(double offset){
        zstack_drawer.modOffset(offset);
    }

    public void focus(double thickness){
        zstack_drawer.modThickness(thickness);
    }
}
