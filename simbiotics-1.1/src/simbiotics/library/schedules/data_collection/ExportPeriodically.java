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

package simbiotics.library.schedules.data_collection;

import simbiotics.core.model.Model;
import simbiotics.core.model.World;
import simbiotics.library.schedules.Schedule;

import java.io.DataInputStream;
import java.io.DataOutputStream;

/**
 * Created by jonny on 26/04/16.
 */
public class ExportPeriodically extends Schedule {
    public boolean export_silently = true;

    public ExportPeriodically(){
        super("export_periodically", true);
    }
    public ExportPeriodically(double period){
        this();
        this.period = period;
    }
    public ExportPeriodically(double period, boolean export_silently){
        this();
        this.period = period;
        this.export_silently = export_silently;
    }
    public ExportPeriodically getCopy(){
        return new ExportPeriodically(period, export_silently);
    }


    public void run(){
        double time = World.getInstance().getWorldTime();
        if(time < (last_run + period)) return;
        last_run = time;
        World.getInstance().finishExporters(export_silently);
    }

    public void init(Model model){

    }

    @Override
    public void deserialize(DataInputStream is){

    }

    @Override
    public void serialize(DataOutputStream os){

    }
}
