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

package simbiotics.library.exporters.sampler.samples;

import simbiotics.plugs.base.Sample;
import simbiotics.core.model.World;
import simbiotics.library.devices.molecular_dynamics.MeanSquaredDisplacement;

/**
 * Created by jonny on 26/01/17.
 */

public class MSD extends Sample {

    public String device_id;
    public String cell_name = "";

    public MSD(){
        this("msd");
    }
    public MSD(String device_id){
        this(device_id, "");
    }
    public MSD(String device_id, String cell_name){
        this.title = "msd";
        this.cell_name = cell_name;
        this.device_id = device_id;
        if(cell_name.equals("")){
            if(World.getInstance().getDevice(device_id) == null){
                MeanSquaredDisplacement msd_device = new MeanSquaredDisplacement();
                World.getInstance().installDevice(msd_device, device_id);
            }
        }else{
            MeanSquaredDisplacement msd_device = new MeanSquaredDisplacement();
            msd_device.addNamedCellToTrack(cell_name);
            World.getInstance().installDevice(msd_device, this.device_id = device_id + "_" + cell_name);

        }
    }
    public double takeSample(){
        return World.getInstance().<MeanSquaredDisplacement>getDeviceCasted(device_id).automate();
    }

    public String getID(){
        return device_id;
    }
}