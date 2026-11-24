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

import simbiotics.core.objects.PhysicalBond;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.solvers.CollisionSolver;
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
public class SolidAdhesiveCollisions extends CollisionSolver {
    private static SolidAdhesiveCollisions instance = null;

    public SolidAdhesiveCollisions(){
        super("solid_adhesive");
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
    public static SolidAdhesiveCollisions getInstance(){
        if(instance == null) instance = new SolidAdhesiveCollisions();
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
        double[][] forces = computeForce(a.getMassLocation(), a.getRadius(), b.getMassLocation(), b.getRadius(), a.getVelocity(), b.getVelocity(), a.getMass(), b.getMass());
        b.applyForce(forces[1]);
        return forces[0];
    }



    private double[][] computeForce(double[] c1, double r1, double[] c2, double r2, double[] v1, double[] v2, double m1, double m2){

        // get the line between the two points
        double[] line = World.getInstance().getShortestVectorBetween(c2, c1);

        // get the distance between the two points (length of the line)
        double distance = norm(line);

        // the overlap distance (how much one penetrates in the other)
        double delta = r1 + r2 - distance;

        // if no overlap : no force
        if(delta <= 0) return new double[][]{{0.0, 0.0, 0.0}, {0.0, 0.0, 0.0}};

        // calculate the relative velocity
        double[] rel_vel = Matrix.subtract(v2, v1);

        // calculate the hit velocity
        double[] hit_vel = Matrix.scalarMult(Matrix.dot(rel_vel, line) / Matrix.dot(line, line), line);

        /*double max_vel = 20;
        for(int i = 0; i < hit_vel.length; i++)
            hit_vel[i] = hit_vel[i] > max_vel ? max_vel : hit_vel[i]; */

        // calculate the mass ratios
        double elasticity = Constants.get("COLLISION_ELASTICITY");
        double massRatios = ((1 + elasticity) * (m1 * m2)) / (m1 + m2);

        // calculate the impulses (translate into a force (by dividing by timestep))
        double[] p1 = scalarMult(massRatios / Constants.get("TIME_STEP"), hit_vel);
        double[] p2 = scalarMult(-1, p1);

        // return the calculated forces
        return new double[][]{p1, p2};
    }



    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    public void deserialize(DataInputStream is) throws IOException{

    }

    public void serialize(DataOutputStream os) throws IOException {

    }
}
