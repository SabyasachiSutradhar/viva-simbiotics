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

package simbiotics.library.physics.forces;

import cx3dp.utilities.Matrix;
import simbiotics.utils.json.JSONObject;
import simbiotics.core.objects.PhysicalForce;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.objects.PhysicalNode;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;

/**
 * Created by jonny on 12/07/15.
 */
public class CollisionsRange extends PhysicalForce {

    private ArrayList<Geometry> collision_partners;
    private double range;

    /** Constructors **/
    public CollisionsRange(){
        super("capsule_collisions");
    }
    public CollisionsRange(double range){
        this("capsule_collisions", range);
    }
    public CollisionsRange(String id, double range){
        super(id);
        this.range = range;
    }

    /** Get the force of gravity **/
    public double[] getForce(Geometry geometry){
        double[] total_force_from_neighbours = {0.0, 0.0, 0.0};
        double[] force_from_neighbour;

        // for each neighbour
        for(PhysicalNode neighbour: geometry.getNeighboringPhysicalNodes(4)){
            // check this neighbour is a physical object
            Geometry other_geometry = (Geometry)neighbour;
            if(geometry.getId() < other_geometry.getId())
                continue;

            if(!other_geometry.isGeometric())
                continue;

            // calculate any force from this neighbour
            force_from_neighbour = other_geometry.getForceOn(geometry);

            if(Matrix.norm(force_from_neighbour) <= 0)
                continue;

            // FORCE
            total_force_from_neighbours = Matrix.add(total_force_from_neighbours, force_from_neighbour);

            // PRESSURE
            double pressure = Matrix.norm(force_from_neighbour);
            geometry.addPressure(pressure);
            other_geometry.addPressure(pressure);
        }

        // set the overall pressure acting on this geometry


        // return the overall collision forces acting on it
        return total_force_from_neighbours;
    }

    /** Get a copy of this gravity component **/
    public CollisionsRange getCopy(){
        return new CollisionsRange(id, range);
    }

    @Override
    public void parseJSONParameters(JSONObject force_data) {

    }

    @Override
    public void deserialize(DataInputStream is) throws IOException{

    }

    @Override
    public void serialize(DataOutputStream os) throws IOException{

    }
}
