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

import cx3dp.spacialOrganisation.PartitionManagerResolver;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.plugs.base.Device;
import simbiotics.core.model.World;
import simbiotics.library.structures.Pair;
import simbiotics.library.structures.Position;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 12/07/15.
 */
public class qChemicalFieldImager extends Device {

    public Axis[] axes;
    public double[] resolution;
    public double[] limit;
    public HashMap<Axis, Double> plane_locks;
    public ArrayList<String> chemical_species;
    public boolean interpolated = false;
    public HashMap<String, HashMap<Position, Pair<Double, Double>>> last_image;

    /** Constructors and copy**/
    public qChemicalFieldImager(){
        super();
        axes = new Axis[]{Axis.X, Axis.Y, Axis.Z};
        resolution = new double[]{5, 5, 5};
        plane_locks = new HashMap<>();
    }
    public qChemicalFieldImager(HashMap<Axis, Double> plane_locks){
        this();
        for(Map.Entry<Axis, Double> plane_lock : plane_locks.entrySet())
            this.plane_locks.put(plane_lock.getKey(), plane_lock.getValue());
    }
    public qChemicalFieldImager(Pair<Axis, Double>... plane_locks){
        this();
        for(Pair<Axis, Double> plane_lock : plane_locks)
            this.plane_locks.put(plane_lock.key, plane_lock.value);
    }

    public qChemicalFieldImager getCopy(){
        qChemicalFieldImager imager = new qChemicalFieldImager(plane_locks);
        imager.interpolated = interpolated;
        return imager;
    }

    /** Initialise the substance sampler **/
    public void init(Model model){
        limit = new double[axes.length];
        for(int i = 0; i < axes.length; i++)
            limit[i] = World.getInstance().getMaxBounds()[axes[i].ordinal()];
        chemical_species = World.getInstance().getChemicalSpecies();
    }

    /** Run and get map **/
    public HashMap<String, HashMap<Position, Pair<Double, Double>>> automate(){

        HashMap<String, HashMap<Position, Pair<Double, Double>>> total_image = new HashMap<>();

        for(int chemical_index = 0; chemical_index < chemical_species.size(); chemical_index++){
            String chemical_id = chemical_species.get(chemical_index);
            HashMap<Position, Pair<Double, Double>> field_image = new HashMap<>();
            for(int i = 0; i < (planeLock(Axis.X) ? 1 : (limit[0] / resolution[0]) * 2); i++){
                for(int j = 0; j < (planeLock(Axis.Y) ? 1 : (limit[1] / resolution[1]) * 2); j++){
                    for(int k = 0; k < (planeLock(Axis.Z) ? 1 : (limit[2] / resolution[2]) * 2); k++){
                        double[] position = new double[axes.length];
                        position[0] = planeLock(axes[0]) ? getPlane(axes[0]) :  (i * resolution[0]) - limit[0] + 1;
                        position[1] = planeLock(axes[1]) ? getPlane(axes[1]) :  (j * resolution[1]) - limit[1] + 1;
                        position[2] = planeLock(axes[2]) ? getPlane(axes[2]) :  (k * resolution[2]) - limit[2] + 1;
                        Position calculated_position = new Position(position);
                        double concentration = interpolated ? World.getInstance().getExtracellularSheppardConcentration(chemical_id, position) : World.getInstance().getExtracellularConcentration(chemical_id, position);
                        double quantity = PartitionManagerResolver.I().getLocalPartitionManagerAt(position).getDiffusionNode().getChemical(chemical_id, position).getQuantity();
                        field_image.put(calculated_position, new Pair(concentration, quantity));
                    }
                }
            }
            total_image.put(chemical_species.get(chemical_index), field_image);
        }
        last_image = total_image;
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
}
