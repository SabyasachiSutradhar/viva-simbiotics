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

package simbiotics.library.physics.systems.collisions;

import simbiotics.core.solvers.CollisionSolver;
import simbiotics.core.engine.Constants;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.model.World;
import cx3dp.utilities.Matrix;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static cx3dp.utilities.Matrix.*;

/**
 * Created by jonny on 11/07/15.
 */
public class StandardCollisions extends CollisionSolver {
    private static StandardCollisions instance = null;

    public StandardCollisions(){
        super("standard");
    }

    @Override
    public CollisionSolver installInto(Geometry geometry){
        return this; //}new StandardCollisions();
    }

    /**
     * Get instance of the collider
     **/
    public static StandardCollisions getInstance(){
        if(instance == null) instance = new StandardCollisions();
        return instance;
    }

    /**
     * Returns ture if Geometry 'a' is in contact 'b'
     **/
    @Override
    public boolean isContacting(Geometry a, Geometry b){
        double[] force = getForceOn(a, b);
        if(norm(force) > 1E-15) return true;
        return false;
    }

    /**
     * Get the force acting on Geometry 'a' from 'b'
     **/
    @Override
    public double[] getForceOn(Geometry a, Geometry b){
       return computeForce(a.getMassLocation(), a.getRadius(), b.getMassLocation(), b.getRadius());
    }


    /**
     * Compute to force between two points with a given cell_radius
     **/
    private double[] computeForce(double[] c1, double r1, double[] c2, double r2){

        // get the line between the two points
        double[] line = World.getInstance().getShortestVectorBetween(c2, c1);

        // get the distance between the two points (length of the line)
        double distance = norm(line);

        // the overlap
        double delta = r1 + r2 - distance;

        // if no overlap : no force
        if(delta <= 0)
            return new double[]{0.0, 0.0, 0.0};

        // the force itself
        double k = Constants.get("COLLISION_SPRING_CONSTANT");

        double[] dir = normalize(Matrix.subtract(c1, c2));
        double[] line_2 = Matrix.subtract(c2, c1);

        // if this is a collision through a boundary, invert the force
        if(line[0] != line_2[0] || line[1] != line_2[1] || line[2] != line_2[2]){
            dir[0] *= -1;
            dir[1] *= -1;
            dir[2] *= -1;
        }

        double squeeze = delta * k;
        double[] force_pair = Matrix.scalarMult(squeeze, dir);
        double force_norm = norm(force_pair);

        if(force_norm < Math.min(r1, r2) * Constants.get("TIME_STEP"))
            force_pair = scalarMult(Math.min(r1, r2) * Constants.get("TIME_STEP"), normalize(force_pair));

        return force_pair;
    }


    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    public void deserialize(DataInputStream is) throws IOException{

    }

    public void serialize(DataOutputStream os) throws IOException {

    }
}
