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
import simbiotics.library.structures.Pair;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 12/07/15.
 */
public class qChemicalFieldCapturer extends Device {

    Axis[] axes;
    double[] resolution;
    double[] limit;
    HashMap<Axis, Double> plane_locks;
    ArrayList<String> chemical_species;
    boolean interpolated = false;
    Axis frame_axis = Axis.Z;

    /** Constructors and copy**/
    public qChemicalFieldCapturer(){
        super();
        axes = new Axis[]{Axis.X, Axis.Y, Axis.Z};
        resolution = new double[]{5, 5, 5};
        plane_locks = new HashMap<>();
    }
    public qChemicalFieldCapturer(Axis frame_axis){
        super();
        this.frame_axis = frame_axis;
        axes = new Axis[]{Axis.X, Axis.Y, Axis.Z};
        resolution = new double[]{5, 5, 5};
        plane_locks = new HashMap<>();
    }
    public qChemicalFieldCapturer(HashMap<Axis, Double> plane_locks){
        this();
        for(Map.Entry<Axis, Double> plane_lock : plane_locks.entrySet())
            this.plane_locks.put(plane_lock.getKey(), plane_lock.getValue());
    }
    public qChemicalFieldCapturer(Pair<Axis, Double>... plane_locks){
        this();
        for(Pair<Axis, Double> plane_lock : plane_locks)
            this.plane_locks.put(plane_lock.key, plane_lock.value);
    }

    public qChemicalFieldCapturer getCopy(){
        qChemicalFieldCapturer capturer =  new qChemicalFieldCapturer(plane_locks);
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
    public HashMap<String, double[][][]> automate(){

        HashMap<String, double[][][]> total_image = new HashMap<>();
        double margin = 0.01;

        for(int chemical_index = 0; chemical_index < chemical_species.size(); chemical_index++){
            String chemical_id = chemical_species.get(chemical_index);
            int x_indices = planeLock(Axis.X) ? 1 : (int)(limit[0] / resolution[0]) * 2;
            int y_indices = planeLock(Axis.Y) ? 1 : (int)(limit[1] / resolution[1]) * 2;
            int z_indices = planeLock(Axis.Z) ? 1 : (int)(limit[2] / resolution[2]) * 2;
            x_indices = x_indices <= 0 ? 1 : x_indices;
            y_indices = y_indices <= 0 ? 1 : y_indices;
            z_indices = z_indices <= 0 ? 1 : z_indices;

            System.out.println("x_indices: " + x_indices);
            System.out.println("y_indices: " + y_indices);
            System.out.println("z_indices: " + z_indices);


            int[] order = new int[3];
            if(frame_axis == Axis.Z){
                order[0] = z_indices;
                order[1] = x_indices;
                order[2] = y_indices;
            }
            if(frame_axis == Axis.Y){
                order[0] = y_indices;
                order[1] = x_indices;
                order[2] = z_indices;
            }
            if(frame_axis == Axis.X){
                order[0] = x_indices;
                order[1] = y_indices;
                order[2] = z_indices;
            }
            double[][][] field_image = new double[order[0]][order[1]][order[2]];

            for(int i = 0; i < x_indices; i++){
                for(int j = 0; j < y_indices; j++){
                    for(int k = 0; k < z_indices; k++){
                        double[] position = new double[axes.length];
                        position[0] = planeLock(axes[0]) ? getPlane(axes[0]) :  (i * resolution[0]) - limit[0] + margin;
                        position[1] = planeLock(axes[1]) ? getPlane(axes[1]) :  (j * resolution[1]) - limit[1] + margin;
                        position[2] = planeLock(axes[2]) ? getPlane(axes[2]) :  (k * resolution[2]) - limit[2] + margin;
                        double concentration = interpolated ? World.getInstance().getExtracellularSheppardConcentration(chemical_id, position) : World.getInstance().getExtracellularConcentration(chemical_id, position);

                        int[] index = new int[3];
                        if(frame_axis == Axis.Z){
                            index[0] = k;
                            index[1] = i;
                            index[2] = j;
                        }
                        if(frame_axis == Axis.Y){
                            index[0] = j;
                            index[1] = i;
                            index[2] = k;
                        }
                        if(frame_axis == Axis.X){
                            index[0] = i;
                            index[1] = j;
                            index[2] = k;
                        }

                        field_image[index[0]][index[1]][index[2]] = concentration;
                    }
                }
            }
            total_image.put(chemical_species.get(chemical_index), field_image);
        }
        return total_image;
    }

    private boolean planeLock(Axis axis){
        for(Map.Entry<Axis, Double> plane_lock : plane_locks.entrySet())
            if(plane_lock.getKey().ordinal() == axis.ordinal())
                return true;
        return false;
    }

    private double getPlane(Axis axis){
        return plane_locks.get(axis);
    }

    public void setFrameAxis(Axis frame_axis){
        this.frame_axis = frame_axis;
    }
}
