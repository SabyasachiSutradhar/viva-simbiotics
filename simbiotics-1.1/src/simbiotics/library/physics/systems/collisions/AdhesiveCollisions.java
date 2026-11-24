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
import simbiotics.core.model.World;
import simbiotics.core.engine.Constants;
import cx3dp.utilities.Matrix;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static cx3dp.utilities.Matrix.*;

/**
 * Created by jonny on 11/07/15.
 */
public class AdhesiveCollisions extends CollisionSolver {
    private static AdhesiveCollisions instance = null;

    public AdhesiveCollisions(){
        super("adhesive");
    }

    @Override
    public CollisionSolver installInto(Geometry geometry){
        return this; //}new StandardCollisions();
    }

    /**
     * Hookes law - Spring force
     **/
    public double[] forceFromPhysicalBond(PhysicalBond bond, Geometry geometry){
        double actual_length, resting_length, extension;
        double[] pointOnOtherPo,
                pointOnPo,
                forceDirection;

        // get the opposing physical object on the spring bond
        Geometry other_geometry = bond.getOppositeGeometry(geometry);

        // get the two points
        pointOnOtherPo = other_geometry.getMassLocation();
        pointOnPo = geometry.getMassLocation();

        // get the line between the points (axis of force)
        forceDirection = subtract(pointOnOtherPo, pointOnPo);

        // get the length of this line
        actual_length = norm(forceDirection);
        resting_length = geometry.getRadius() + other_geometry.getRadius();
        extension = actual_length - resting_length;

        double energy = bond.getSpringConstant() * Math.pow(extension, 2);
        double breaking_energy = bond.getSpringConstant() * Math.pow(resting_length * 0.5, 2);

        if(energy >= breaking_energy)
            if(bond.isBondOfType("cell_surface"))
                World.getInstance().removePhysicalNode(other_geometry);

        // calculate tension
        return Matrix.scalarMult((bond.getSpringConstant() * extension) / actual_length, forceDirection);
    }

    /**
     * Get instance of the collider
     **/
    public static AdhesiveCollisions getInstance(){
        if(instance == null) instance = new AdhesiveCollisions();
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

        double[] force_on_a = new double[]{0.0, 0.0, 0.0};


        force_on_a = computeForce(a.getMassLocation(), a.getRadius(), a.getAdherence(), b.getMassLocation(), b.getRadius(), b.getAdherence());
        double[] force_on_b = {-force_on_a[0], -force_on_a[1], -force_on_a[2]};
        b.applyForce(force_on_b);

        return force_on_a;
    }


    /**
     * Compute to force between two points with a given cell_radius
     **/
    private double[] computeForce(double[] c1, double r1, double a1, double[] c2, double r2, double a2){

        // get the line between the two points
        double[] line = World.getInstance().getShortestVectorBetween(c2, c1);

        // get the distance between the two points (length of the line)
        double distance = norm(line);

        // the overlap distance (how much one penetrates in the other)
        double delta = r1 + r2 - distance;

        // the overlap distance (how much one penetrates in the other)
        double sticky_delta = ((r1 + r2) * 2) - distance;

        // if no overlap : no force
        if(delta > 0){

            // the force itself
            double springconstant = Constants.get("COLLISION_SPRING_CONSTANT");
            double squeeze = delta * delta * springconstant;
            double[] force2on1 = Matrix.scalarMult(squeeze, Matrix.subtract(c1, c2));
            double normOfTheForce = norm(force2on1);

            if(normOfTheForce < Math.min(r1, r2) * Constants.get("TIME_STEP"))
                force2on1 = scalarMult(Math.min(r1, r2) * Constants.get("TIME_STEP"), normalize(force2on1));

            return force2on1;
        }


        // if no overlap : no force
        if(sticky_delta > 0){
            // the force itself
            double spring_constant = (a1 * a2) * -Constants.get("ADHESION_SPRING_CONSTANT");
            //       System.out.println("A1: " + a1 + "\tA2: " + a2 + "\tspring: " + spring_constant);
            double squeeze = sticky_delta * spring_constant;
            double[] force2on1 = Matrix.scalarMult(squeeze, Matrix.subtract(c1, c2));
            double normOfTheForce = norm(force2on1);

            if(normOfTheForce < Math.min(r1, r2) * Constants.get("TIME_STEP"))
                force2on1 = scalarMult(Math.min(r1, r2) * Constants.get("TIME_STEP"), normalize(force2on1));

            //System.out.println(Exporter.formatDoubleArray(force2on1));
            return force2on1;
        }

        return new double[]{0.0, 0.0, 0.0};
    }

    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    public void deserialize(DataInputStream is) throws IOException{

    }

    public void serialize(DataOutputStream os) throws IOException{

    }

}
