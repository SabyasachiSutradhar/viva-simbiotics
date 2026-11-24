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

import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.visualisation.graphics.render.GUIFrame;
import simbiotics.plugs.interfaces.iExecutable;

import java.awt.event.KeyEvent;

/**
 * Created by jonny on 07/02/16.
 */
public class ExportPNGImage implements iExecutable<KeyEvent> {

    @Override
    public void execute(KeyEvent post){
        System.out.println("Exporting a PNG image...");
        String file = SimbioticsConfig.results_dir+"snapshot.png";
        GUIFrame.saveScreenShot(GUIFrame.getCurrent().canvas, file);
        System.out.println("...finished exporting a PNG image!");
    }
}
