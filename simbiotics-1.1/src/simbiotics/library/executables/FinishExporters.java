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

import simbiotics.plugs.interfaces.iDevice;
import simbiotics.core.model.World;
import simbiotics.plugs.interfaces.iExecutable;
import simbiotics.library.devices.video.Camera;

import java.awt.event.KeyEvent;

/**
 * Created by jonny on 07/02/16.
 */
public class FinishExporters implements iExecutable<KeyEvent> {

    @Override
    public void execute(KeyEvent post){
        World world = World.getInstance();
        System.out.println("Finishing all exporters...");
        world.finishExporters();
        for(iDevice device : world.getDevices().values())
            if(device instanceof Camera)
                ((Camera)device).stop();

        System.out.println("...finished exporting!");
    }
}
