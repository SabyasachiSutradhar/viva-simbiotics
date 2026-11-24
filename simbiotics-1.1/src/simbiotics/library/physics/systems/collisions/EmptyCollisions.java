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

import simbiotics.plugs.base.Geometry;
import simbiotics.core.solvers.CollisionSolver;
import simbiotics.core.objects.PhysicalBond;
import cx3dp.utilities.Matrix;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Created by jonny on 11/07/15.
 */
public class EmptyCollisions extends CollisionSolver {
    private static EmptyCollisions instance = null;

    public EmptyCollisions() {
        super("empty");
    }

    @Override
    public CollisionSolver installInto(Geometry geometry) {
        return new EmptyCollisions();
    }

    /** Hookes law - Spring force **/
    public double[] forceFromPhysicalBond(PhysicalBond physicalBond, Geometry po){
        return new double[]{0, 0, 0, 0};
    }

    /**
     * Get instance of the collider
     **/
    public static EmptyCollisions getInstance() {
        if(instance == null) instance = new EmptyCollisions();
        return instance;
    }

    /**
     * Returns ture if Geometry 'a' is in contact 'b'
     **/
    @Override
    public boolean isContacting(Geometry a, Geometry b) {
        double[] force = getForceOn(a, b);
        if (Matrix.norm(force) > 1E-15) return true;
        else return false;
    }

    /**
     * Get the force acting on Geometry 'a' from 'b'
     **/
    public double[][] getForceOnPair(Geometry a, Geometry b) {

        return new double[][]{{0.0, 0.0, 0.0}, {0.0, 0.0, 0.0}, {0.0, 0.0, 0.0}};
    }

    /** Get the force acting on Geometry 'a' from 'b' **/
    @Override
    public double[] getForceOn(Geometry a, Geometry b){
        return new double[]{0, 0, 0, 0};
    }

    private double[][] computeForce(double[] c1, double r1, double[] c2, double r2, double[] v1, double[] v2, double m1, double m2){
        return new double[][]{{0.0, 0.0, 0.0}, {0.0, 0.0, 0.0}};
    }

    /** Compute to force between two points with a given cell_radius **/
    private double[] computeForce(double[] c1, double r1, double[] c2, double r2){
        return new double[]{0, 0, 0, 0};
    }


    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    public void deserialize(DataInputStream is) throws IOException{

    }

    public void serialize(DataOutputStream os) throws IOException {

    }

}
