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
import simbiotics.core.model.World;
import simbiotics.core.objects.PhysicalForce;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.plugs.base.Geometry;
import simbiotics.utils.json.JSONObject;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Created by jonny on 12/07/15.
 */
public class CollisionsNonSpecific extends PhysicalForce {

    public double spring_constant = 40;
    public double p_adhesion = 1.0;
    public double range_factor = 2;
    private double time_step;

    /** Constructors **/
    public CollisionsNonSpecific(){
        super("collisions_nonspecific");
        this.time_step = Constants.get("TIME_STEP");
    }
    public CollisionsNonSpecific(double p_adhesion, double range_factor, double spring_constant){
        this();
        this.p_adhesion = p_adhesion;
        this.range_factor = range_factor;
        this.spring_constant = spring_constant;
    }

    /** Get the force of gravity **/
    public double[] getForce(Geometry geometry){
        double[] force_total = {0.0, 0.0, 0.0};
        double[] force_pair;

        // for each neighbour
        double range = range_factor * geometry.getRadius();

        for(PhysicalNode other : geometry.getAgent().getBody().getNeighboringPhysicalNodes(range)){

            if(!other.isGeometric())
                continue;

            // pair iterator - only check against cells with a greater id
            Geometry other_geometry = (Geometry)other;
            if(geometry.getId() > other_geometry.getId())
                continue;

            // skip if same cell (same agent id)
            if(geometry.getAgent().getID() == other_geometry.getAgent().getID())
                continue;

            // 'roll dice' on adhesion event occurring
            if(Math.random() > p_adhesion * time_step)
                continue;

            // get the line and the distance between the two cell's center points
            double[] line = World.getInstance().getShortestVectorBetween(geometry, other_geometry);
            double distance = Matrix.norm(line);

            // get the cell's radii
            double r1 = geometry.getRadius();
            double r2 = other_geometry.getRadius();

            // if the distance between the cells is the sum or their radii plus some small margin, then don't interact (otherwise they force an overlap and collision forces are very high)
            if(distance <= (r1 + r2) * 1.01)
                continue;

            // get the direction which the force acts
            double[] dir = Matrix.normalize(line);


            // calculate the critical force (k/max_range^2)
            double force_crit = spring_constant / (range * range);

            // calculate the magnitude of the force of interaction (k/distance^2 - k/max_range^2)
            double force = spring_constant / (distance * distance);
            force -= force_crit;

            // calculate the force vector based on the magnitude and the direction
            double[] total_force = Matrix.scalarMult(force, dir);
            double normOfTheForce = Matrix.norm(total_force);
            if(normOfTheForce < Math.min(r1, r2) * Constants.get("TIME_STEP"))
                total_force = Matrix.scalarMult(Math.min(r1, r2) * Constants.get("TIME_STEP"), Matrix.normalize(total_force));

            // apply the force to the two cells
            force_total = Matrix.add(force_total, Maths.negativeMatrix(total_force));
            other_geometry.applyForce(total_force);
        }

        // return the overall collision forces acting on it
        return force_total;
    }

    /** Get a copy of this gravity component **/
    public CollisionsNonSpecific getCopy(){
        return new CollisionsNonSpecific();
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
