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

import cx3dp.utilities.Matrix;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.solvers.CollisionSolver;
import simbiotics.core.model.World;
import simbiotics.core.engine.Constants;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static cx3dp.utilities.Matrix.*;

/**
 * Created by jonny on 11/07/15.
 */
public class StandardCollisionsOutdated extends CollisionSolver {
    private static StandardCollisionsOutdated instance = null;

    public StandardCollisionsOutdated(){
        super("standard");
    }

    @Override
    public CollisionSolver installInto(Geometry geometry){
        return this; //}new StandardCollisions();
    }

    /**
     * Get instance of the collider
     **/
    public static StandardCollisionsOutdated getInstance(){
        if(instance == null) instance = new StandardCollisionsOutdated();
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
       /* boolean harolds_equations = false;

        if(!harolds_equations){
            double[] force_on_a = new double[]{0.0, 0.0, 0.0};

            if(a instanceof NewRod && b instanceof NewRod){
                NewRod rod_a = (NewRod)a;
                NewRod rod_b = (NewRod)b;
                force_on_a = computeRodForce(rod_a.getPointA(), rod_a.getPointB(), a.getRadius(), rod_b.getPointA(), rod_b.getPointB(), b.getRadius(), a.getVelocity(), b.getVelocity(), a.getMass(), b.getMass());
            }else{
                force_on_a = computeForce(a.getMassLocation(), a.getRadius(), b.getMassLocation(), b.getRadius());
                double[] force_on_b = {-force_on_a[0], -force_on_a[1], -force_on_a[2]};
                //b.applyForce(force_on_b);
            }
            return force_on_a;
        }else{
            double[][] forces = computeForce(a.getMassLocation(), a.getRadius(), b.getMassLocation(), b.getRadius(), a.getVelocity(), b.getVelocity(), a.getMass(), b.getMass());
            b.applyForce(forces[1]);
            return forces[0];
        }*/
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


    private double[][] computeForce(double[] c1, double r1, double[] c2, double r2, double[] v1, double[] v2, double m1, double m2){

        // get the line between the two points
        double[] line = World.getInstance().getShortestVectorBetween(c2, c1);

        // get the distance between the two points (length of the line)
        double distance = norm(line);

        // the overlap distance (how much one penetrates in the other)
        double delta = r1 + r2 - distance;

        // if no overlap : no force
        if(delta <= 0)
            return new double[][]{{0.0, 0.0, 0.0}, {0.0, 0.0, 0.0}};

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

    /**
     * Compute to force between two points with a given cell_radius
     **/
    private double[] computeRodForce(double[] c1a, double[] c1b, double r1, double[] c2a, double[] c2b, double r2, double[] v1, double[] v2, double m1, double m2){

        /** 1) Sphere to sphere collision **/
        double[][] points = {c1a, c1b, c2a, c2b};
        int p = 0, q = 2, n = 0;
        while(n++ < 3){


            // get the line between the two points
            double[] line = subtract(points[p], points[q]);

            // get the distance between the two points (length of the line)
            double distance = norm(line);

            // the overlap distance (how much one penetrates in the other)
            double delta = r1 + r2 - distance;

            // if no overlap : no force
            if(delta <= 0){
                if(n % 2 == 1){
                    q++;
                }
                if(n == 2){
                    p++;
                    q--;
                }
                continue;
            }

            /*
            // calculate the relative velocity
            double[] rel_vel = Matrix.subtract(v2, v1);

            // calculate the hit velocity
            double[] hit_vel = Matrix.scalarMult(Matrix.dot(rel_vel, line) / Matrix.dot(line, line), line);

            double max_vel = 1;

            for(int i = 0; i < hit_vel.length; i++)
                hit_vel[i] = hit_vel[i] < max_vel ? hit_vel[i] > -max_vel ? hit_vel[i] : -max_vel : max_vel;

            // calculate the mass ratios
            double massRatios = (2 * (m1 * m2)) / (m1 + m2);

            // calculate the impulses (translate into a force (by dividing by timestep))
            double[] p1 = scalarMult(massRatios / Constants.get("TIME_STEP"), hit_vel);
            double[] p2 = scalarMult(-1, p1);

            return */
        }
        return new double[]{0.0, 0.0, 0.0};
    }


    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    public void deserialize(DataInputStream is) throws IOException{

    }

    public void serialize(DataOutputStream os) throws IOException {

    }
}
