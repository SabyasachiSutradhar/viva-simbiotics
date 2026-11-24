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
public class CameraRotate  extends Schedule {
    public double speed = 0;
    public Axis axis = Axis.X;

    public CameraRotate(){
        super("camera_rotate", true);
    }
    public CameraRotate(Axis axis, double speed){
        this(axis, speed, Constants.get("TIME_STEP"));
    }
    public CameraRotate(Axis axis, double speed, double period){
        this();
        this.period = period;
        this.axis = axis;
        this.speed = speed;
    }
    public CameraRotate getCopy(){
        return new CameraRotate(axis, speed, period);
    }

    public void run(){
        double time = World.getInstance().getWorldTime();
        if(time < (last_run + period)) return;
        last_run = time;
        rotate();
    }

    public void rotate(){
        switch(axis){
            case X:
                GUIFrame.getCurrent().canvas.rotateAroundX(speed);
                break;
            case Y:
                GUIFrame.getCurrent().canvas.rotateAroundY(speed);
                break;
            case Z:
                GUIFrame.getCurrent().canvas.rotateAroundZ(speed);
                break;
        }
    }

    public void init(Model model){

       // GUIFrame.getCurrent().canvas.rotateAroundX(100);
    }



    @Override
    public void deserialize(DataInputStream is){

    }

    @Override
    public void serialize(DataOutputStream os){

    }
}
