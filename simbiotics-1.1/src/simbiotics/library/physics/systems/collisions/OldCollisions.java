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
import simbiotics.core.engine.Constants;
import cx3dp.utilities.Matrix;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static cx3dp.utilities.Matrix.*;

/**
 * Created by jonny on 11/07/15.
 */
public class OldCollisions extends CollisionSolver {
    private static OldCollisions instance = null;

    public OldCollisions() {
        super("old");
    }

    @Override
    public CollisionSolver installInto(Geometry geometry) {
        return new OldCollisions();
    }

    /** Hookes law - Spring force **/
    public double[] forceFromPhysicalBond(PhysicalBond physicalBond, Geometry po){
        double actualLength, extension;
        double[] pointOnOtherPo,
                pointOnPo,
                forceDirection;

        // get the opposing physical object on the spring bond
        Geometry otherPo = physicalBond.getOppositeGeometry(po);

        // get the two points
        pointOnOtherPo = otherPo.getMassLocation();
        pointOnPo = po.getMassLocation();

        // get the line between the points (axis of force)
        forceDirection = subtract(pointOnOtherPo, pointOnPo);

        // get the length of this line
        actualLength = norm(forceDirection);

        // CHECK - should never be the case, but who knows... then we avoid division by 0
        if(actualLength == 0) return new double[]{0, 0, 0, 0};

        // calculate extension
        extension = actualLength - physicalBond.getRestingLength();

        // calculate tension
        return Matrix.scalarMult((physicalBond.getSpringConstant() * extension) / actualLength, forceDirection);
    }

    /**
     * Get instance of the collider
     **/
    public static OldCollisions getInstance() {
        if(instance == null) instance = new OldCollisions();
        return instance;
    }

    /**
     * Returns ture if Geometry 'a' is in contact 'b'
     **/
    @Override
    public boolean isContacting(Geometry a, Geometry b) {
        double[] force = getForceOn(a, b);
        if (norm(force) > 1E-15) return true;
        else return false;
    }

    /**
     * Get the force acting on Geometry 'a' from 'b'
     **/
    public double[][] getForceOnPair(Geometry a, Geometry b) {
        /**double[] v1 = a.getVelocity(),
                 v2 = b.getVelocity();
        double m1 = a.getMass(),
               m2 = b.getMass();

        double[][] forces = computeForce(a.getMassLocation(), a.getDiameter() / 2, b.getMassLocation(), b.getDiameter() / 2, v1, v2, m1, m2);
        a.apply_force(forces[0]);
        b.apply_force(forces[1]);

        return forces;
        **/

        a.applyForce(computeForce(a.getMassLocation(), a.getDiameter() / 2, b.getMassLocation(), b.getDiameter() / 2));
        b.applyForce(computeForce(b.getMassLocation(), b.getDiameter() / 2, a.getMassLocation(), a.getDiameter() / 2));
        return new double[][]{{0.0, 0.0, 0.0}, {0.0, 0.0, 0.0}, {0.0, 0.0, 0.0}};
    }

    /** Get the force acting on Geometry 'a' from 'b' **/
    @Override
    public double[] getForceOn(Geometry a, Geometry b){
        double[] v1 = a.getVelocity(),
                v2 = b.getVelocity();
        double m1 = a.getMass(),
                m2 = b.getMass();

        double[][] temp = computeForce(a.getMassLocation(), a.getDiameter() / 2, b.getMassLocation(), b.getDiameter() / 2, v1, v2, m1, m2);
        return temp[0];
    }

    private double[][] computeForce(double[] c1, double r1, double[] c2, double r2, double[] v1, double[] v2, double m1, double m2){
        // get the line between the two points
        double[] line = subtract(c2, c1);

        // get the distance between the two points (length of the line)
        double distance = norm(line);

        // if the spheres overlaps
        if(r1 + r2 > distance){
            double[] unit = normalize(line);

            // break down the velocities into components x and y (CAUTION: does not correlate to X and Y axis)
            double[] v_1transfer = scalarMult(dot(v1, unit), v1);
            double[] v_2transfer = scalarMult(-dot(v2, unit), v2);

            v_1transfer = scalarMult(1 / norm(v1), v_1transfer);
            v_2transfer = scalarMult(1 / norm(v2), v_2transfer);

            // calculate the impulses
            double massRatios = ((2 * m1) * m2) / (m1 + m2);
            double[] p1 = scalarMult(massRatios, subtract(v_2transfer, v_1transfer));
            double[] p2 = scalarMult(massRatios, subtract(v_1transfer, v_2transfer));

            p1 = scalarMult(0.5 / Constants.get("TIME_STEP"), p1);
            p2 = scalarMult(0.5 / Constants.get("TIME_STEP"), p2);

            return new double[][]{p1, p2};
        }
        return new double[][]{{0.0, 0.0, 0.0}, {0.0, 0.0, 0.0}};
    }

    /** Compute to force between two points with a given cell_radius **/
    private double[] computeForce(double[] c1, double r1, double[] c2, double r2){
        double distanceBetweenCenters = Matrix.distance(c1, c2);

        // the overlap distance (how much one penetrates in the other)
        double delta = r1 + r2 - distanceBetweenCenters;

        // if no overlap : no force
        if(delta <= 0) return new double[] {0,0,0};

    //    System.out.println("delta: " + delta);
        // the force itself
        double springconstant = 0.5;
        double squeeze = delta*delta*springconstant;
        double[] force2on1 = Matrix.scalarMult(squeeze, Matrix.subtract(c1, c2));
        double normOfTheForce = norm(force2on1);

        if(normOfTheForce < Math.min(r1,r2)*Constants.get("TIME_STEP"))
            force2on1 = scalarMult(Math.min(r1,r2)*Constants.get("TIME_STEP"), normalize(force2on1));

       // force2on1 = scalarMult(20, force2on1);


       // System.out.println("force: " + force2on1[0] + ", " + force2on1[1] + ", " + force2on1[2]);
        double[] impulse = Matrix.scalarMult(1 / Constants.get("TIME_STEP"), force2on1);


        return impulse;
    }


    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    public void deserialize(DataInputStream is) throws IOException{

    }

    public void serialize(DataOutputStream os) throws IOException {

    }
}
