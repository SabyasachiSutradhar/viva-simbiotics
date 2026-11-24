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
import simbiotics.core.objects.PhysicalForce;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.utils.json.JSONObject;
import simbiotics.utils.maths.Maths;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;

/**
 * Created by jonny on 12/07/15.
 */
public class Collisions extends PhysicalForce {

    private ArrayList<Geometry> collision_partners;

    /** Constructors **/
    public Collisions(){
        super("collisions");
    }
    public Collisions(String id){
        super(id);
    }

    /** Get the force of gravity **/
    public double[] getForce(Geometry geometry){
        double[] force_total = {0.0, 0.0, 0.0};
        double[] force_pair;

        // for each neighbour
        for(PhysicalNode neighbour: geometry.getNeighboringPhysicalNodes()){
            // check this neighbour is a physical object
            Geometry other_geometry = (Geometry)neighbour;

            if(geometry.getId() < other_geometry.getId())
                continue;

            if(!other_geometry.isGeometric())
                continue;

            // calculate any force from this neighbour
            force_pair = other_geometry.getForceOn(geometry);

            // FORCE
            force_total = Matrix.add(force_total, force_pair);
            other_geometry.applyForce(Maths.negativeMatrix(force_pair), true);
            geometry.addPressure(Matrix.norm(force_pair));
        }

        // return the overall collision forces acting on it
        return force_total;
    }

    /** Get a copy of this gravity component **/
    public Collisions getCopy(){
        return new Collisions();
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
