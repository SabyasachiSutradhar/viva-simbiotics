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

package simbiotics.library.devices.chemicals;

import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.plugs.base.Device;
import simbiotics.core.model.World;
import simbiotics.library.devices.chemicals.grid_samples.iGridSample;
import simbiotics.library.structures.Pair;
import simbiotics.utils.tools.model_encoding.Encoding;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 12/07/15.
 */
public class qGridCapturer<T> extends Device {

    public Axis[] axes;
    public double[] resolution;
    public double[] limit;
    public HashMap<Axis, Double> plane_locks;
    public ArrayList<String> chemical_species;
    public boolean interpolated = false;
    public Axis frame_axis = Axis.Z;
    public iGridSample sample_protocol;

    /** Constructors and copy**/
    public qGridCapturer(){
        super();
        axes = new Axis[]{Axis.X, Axis.Y, Axis.Z};
        resolution = new double[]{5, 5, 5};
        plane_locks = new HashMap<>();
    }
    public qGridCapturer(Axis frame_axis){
        super();
        this.frame_axis = frame_axis;
        axes = new Axis[]{Axis.X, Axis.Y, Axis.Z};
        resolution = new double[]{5, 5, 5};
        plane_locks = new HashMap<>();
    }
    public qGridCapturer(HashMap<Axis, Double> plane_locks){
        this();
        for(Map.Entry<Axis, Double> plane_lock : plane_locks.entrySet())
            this.plane_locks.put(plane_lock.getKey(), plane_lock.getValue());
    }
    public qGridCapturer(Pair<Axis, Double>... plane_locks){
        this();
        for(Pair<Axis, Double> plane_lock : plane_locks)
            this.plane_locks.put(plane_lock.key, plane_lock.value);
    }

    public qGridCapturer getCopy(){
        qGridCapturer capturer =  new qGridCapturer(plane_locks);
        capturer.interpolated = interpolated;
        return capturer;
    }

    /** Initialise the substance sampler **/
    public void init(Model model){
        limit = new double[axes.length];
        for(int i = 0; i < axes.length; i++)
            limit[i] = World.getInstance().getMaxBounds()[axes[i].ordinal()];
        chemical_species = World.getInstance().getChemicalSpecies();
    }

    /** Run and get map **/
    public T automate(){
        Encoding encoding = new Encoding();
        encoding.addData("capturer", this);
        return (T)sample_protocol.takeSample(encoding);
    }

    public void setSampleProtocol(iGridSample sample_protocol){
        this.sample_protocol = sample_protocol;
    }

    public boolean planeLock(Axis axis){
        for(Map.Entry<Axis, Double> plane_lock : plane_locks.entrySet())
            if(plane_lock.getKey().ordinal() == axis.ordinal())
                return true;
        return false;
    }

    public double getPlane(Axis axis){
        return plane_locks.get(axis);
    }

    public void setFrameAxis(Axis frame_axis){
        this.frame_axis = frame_axis;
    }
}
