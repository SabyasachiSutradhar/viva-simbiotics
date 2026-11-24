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

package simbiotics.library.loader.launcher;

import simbiotics.plugs.interfaces.iLauncher;
import simbiotics.core.model.World;
import simbiotics.visualisation.renderer.AnimationRenderer;

import java.io.IOException;
import java.util.HashMap;

/**
 * Created by jonny on 14/05/16.
 */
public class AnimationLauncher implements iLauncher {
    public void boot(HashMap<String, Object> data){
        try{

            AnimationRenderer renderer = new AnimationRenderer();
            renderer.start = Integer.valueOf(String.valueOf(data.get("start")));
            renderer.end = Integer.valueOf(String.valueOf(data.get("end")));
            renderer.interval = Integer.valueOf(String.valueOf(data.get("interval")));
            renderer.sleep_time = Integer.valueOf(String.valueOf(data.get("sleep_time")));
            renderer.directory = String.valueOf(data.get("directory"));
            renderer.animate = true;
            renderer.loadAnimation(String.valueOf(data.get("root")));
            renderer.initialiseArrays();
            renderer.bufferCapsules();
            renderer.removeDuplicateSpheresInCapsules();
            renderer.buildGUI();
            World.pause(0);
            renderer.buildCamera();
            renderer.run();
        } catch (IOException e){
            e.printStackTrace();
        }
    }
}