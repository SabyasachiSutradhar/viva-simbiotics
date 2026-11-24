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
public class CollisionsHertzian extends PhysicalForce {


    public double spring_constant = 80;
    public double p_interaction = 100;
    public double range_factor = 3;
    private double time_step;

    /** Constructors **/
    public CollisionsHertzian(){
        super("collisions_hertzian");
        this.time_step = Constants.get("TIME_STEP");
    }
    public CollisionsHertzian(double p_interaction, double range_factor, double spring_constant){
        this();
        this.p_interaction = p_interaction;
        this.range_factor = range_factor;
        this.spring_constant = spring_constant;
    }

    /** Get a copy of this gravity component **/
    public CollisionsHertzian getCopy(){
        return new CollisionsHertzian(p_interaction, range_factor, spring_constant);
    }

    /** Get the force of gravity **/
    public double[] getForce(Geometry geometry){
        double[] force_total = {0.0, 0.0, 0.0};
        double[] force_pair;

        // for each neighbour
        for(PhysicalNode other : geometry.getAgent().getBody().getNeighboringPhysicalNodes(range_factor)){

            if(!other.isGeometric())
                continue;

            // pair iterator - only check against cells with a greater id
            Geometry other_geometry = (Geometry)other;
            if(geometry.getId() > other_geometry.getId())
                continue;

            // 'roll dice' on adhesion event occurring
            if(Math.random() > p_interaction * time_step)
                continue;

            // get the line and the distance between the two cell's center points
            double[] line = World.getInstance().getShortestVectorBetween(geometry, other_geometry);
            double distance = Matrix.norm(line);

            // get the cell's radii
            double r1 = geometry.getRadius();
            double r2 = other_geometry.getRadius();

            // if the distance between the cells is the sum or their radii plus some margin, then don't interact (otherwise they force an overlap and collision forces are very high)
            double overlap = (r1 + r2) - distance;
            if(overlap <= 0)
                continue;

            // get the direction which the force acts
            double[] dir = Matrix.normalize(line);

            // calculate the interaction constant based on the adherence values of the two cells
            double E = -spring_constant;
            double force = E * Math.pow(r1 + r2, 1/2) * Math.pow(overlap, 3/2);

            // calculate the force vector based on the magnitude and the direction
            double[] total_force = Matrix.scalarMult(force, dir);
            double normOfTheForce = Matrix.norm(total_force);
            if(normOfTheForce < Math.min(r1, r2) * time_step)
                total_force = Matrix.scalarMult(Math.min(r1, r2) * time_step, Matrix.normalize(total_force));

            // apply the force to the two cells
            force_total = Matrix.add(force_total, Maths.negativeMatrix(total_force));
            other_geometry.applyForce(total_force, true);
            geometry.addPressure(Matrix.norm(Maths.negativeMatrix(total_force)));
        }

        // return the overall collision forces acting on it
        return force_total;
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
