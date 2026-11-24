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

package simbiotics.library.schedules.camera;

import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.render.GUIFrame;
import simbiotics.library.schedules.Schedule;
import simbiotics.core.engine.Constants;

import java.io.DataInputStream;
import java.io.DataOutputStream;

/**
 * Created by jonny on 26/04/16.
 */
public class CameraPan extends Schedule {

    public double speed = 0;
    public Axis axis = Axis.X;

    public CameraPan(){
        super("camera_pan", true);
    }
    public CameraPan(Axis axis, double speed){
        this(axis, speed, Constants.get("TIME_STEP"));
    }
    public CameraPan(Axis axis, double speed, double period){
        this();
        this.period = period;
        this.axis = axis;
        this.speed = speed;
    }
    public CameraPan getCopy(){
        return new CameraPan(axis, speed, period);
    }


    public void run(){
        double time = World.getInstance().getWorldTime();
        if(time < (last_run + period))
            return;
        last_run = time;
        pan();
    }

    public void pan(){
        GUIFrame.getCurrent().canvas.moveCenter(axis, speed);
    }

    public void init(Model model){

    }

    @Override
    public boolean isPeriodic(){
        return true;
    }



    @Override
    public void deserialize(DataInputStream is){

    }

    @Override
    public void serialize(DataOutputStream os){

    }
}
