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
import simbiotics.core.objects.PhysicalBond;
import simbiotics.core.objects.PhysicalForce;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.plugs.base.Agent;
import simbiotics.visualisation.graphics.drawers.CollisionLineDrawer;
import simbiotics.utils.maths.Maths;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static cx3dp.utilities.Matrix.*;

/**
 * Created by jonny on 12/07/15.
 */
public class GeometryCollisions extends PhysicalForce {


    CollisionLineDrawer drawer;

    ////////////////////////////////////////////////////////////
    ////////////         Constructors               ////////////
    ////////////////////////////////////////////////////////////

    public GeometryCollisions(){
        super("collisions");
    }
    public GeometryCollisions(String id){
        super(id);
    }
    public GeometryCollisions(CollisionLineDrawer drawer){
        this();
        this.drawer = drawer;
    }
    public GeometryCollisions getCopy(){
        return new GeometryCollisions();
    }



    ////////////////////////////////////////////////////////////
    ////////////       Force calculations           ////////////
    ////////////////////////////////////////////////////////////

    public double[] getForce(Geometry geometry){
        double[] force = Maths.generateEmpty3DVector();
        Agent agent = geometry.getAgent();

        // LOOP THROUGH ALL NEIGHBOURS
        for(PhysicalNode neighbour : geometry.getNeighboringPhysicalNodes(10)){
            Geometry other_geometry = (Geometry)neighbour;
            if(geometry.getId() <= other_geometry.getId())
                continue;
            Agent other_agent = other_geometry.getAgent();

            if(other_agent.getID() == agent.getID())
                continue;

            // THIS IS A SEGMENTED OBJECT
            if(agent.getBody().getBodyType().equals("segmented")){

                // SPHERE SPHERE COLLISION
                if(other_agent.getBody().getBodyType().equals("segmented"))
                    force = add(force, collideSphereSphere(geometry, other_geometry));

                // SPHERE TUBE COLLISION
                else if(other_agent.getBody().getBodyType().equals("tubular"))
                    force = add(force, collideSphereTube(geometry, other_geometry));
            }

            // THIS IS A TUBULAR OBJECT
            else if(agent.getBody().getBodyType().equals("tubular")){

                // TUBE SPHERE COLLISION
                if(other_agent.getBody().getBodyType().equals("segmented"))
                    force = add(force, collideSphereTubeTwo(other_geometry, geometry));

                // TUBE TUBE COLLISION
                else if(other_agent.getBody().getBodyType().equals("tubular"))
                    force = add(force, collideTubeTube(geometry, other_geometry));
            }
        }
        return force;
    }

    /** Collide a Tube with a Tube **/
    public double[] collideTubeTube(Geometry geometry, Geometry other_geometry){
        double[] force = Maths.generateEmpty3DVector();

        // loop through all bonds of this geometry
        for(PhysicalBond bond : geometry.getPhysicalBonds()){
            if(!bond.isBondOfType("internal_bond"))
                continue;

            // get the bond partner
            Geometry paired_geometry = bond.getOppositeGeometry(geometry);
            if(geometry.getId() <= paired_geometry.getId())
                continue;

            if(other_geometry.getId() == paired_geometry.getId())
                continue;

            for(PhysicalBond other_bond : other_geometry.getPhysicalBonds()){
                if(!other_bond.isBondOfType("internal_bond"))
                    continue;
                Geometry other_paired_geometry = other_bond.getOppositeGeometry(other_geometry);
                if(other_geometry.getId() <= other_paired_geometry.getId())
                    continue;
                force = Matrix.add(force, tubeCollision(geometry, paired_geometry, other_geometry, other_paired_geometry));
            }
        }
        return force;
    }

    /** Collide a Sphere with a Tube **/
    public double[] collideSphereTube(Geometry geometry, Geometry other_geometry){
        double[] force = Maths.generateEmpty3DVector();

        // loop through all bonds of this geometry
        for(PhysicalBond bond : other_geometry.getPhysicalBonds()){
            if(!bond.isBondOfType("internal_bond"))
                continue;

            // get the bond partner
            Geometry other_paired_geometry = bond.getOppositeGeometry(other_geometry);

            if(other_geometry.getId() <= other_paired_geometry.getId())
                continue;

           /* if(bond.body_type.equals("segmented")){

                // calculate any force from this neighbour
                double[] force_pair = geometry.getForceOn(other_geometry);

                // FORCE
                other_geometry.applyForce(Maths.negativeMatrix(force_pair));

                // PRESSURE
                double pressure = Matrix.norm(force_pair);
                geometry.addPressure(pressure);
                other_geometry.addPressure(pressure);

                double[] force_pair_2 = geometry.getForceOn(other_paired_geometry);
                // FORCE
                other_paired_geometry.applyForce(Maths.negativeMatrix(force_pair_2));

                // PRESSURE
                pressure = Matrix.norm(force_pair_2);
                geometry.addPressure(pressure);
                other_paired_geometry.addPressure(pressure);
                force = Matrix.add(force, Matrix.add(force_pair, force_pair_2));
                continue;
            }*/

            double[] p1 = geometry.getMassLocation();
            double[] l1 = other_geometry.getMassLocation();
            double[] l2 = other_paired_geometry.getMassLocation();

            double r1 = geometry.getRadius();
            double r2 = other_geometry.getRadius();

            double length = Matrix.dot(Matrix.subtract(p1, l1), Matrix.subtract(l2, l1));
            double tube_length = Matrix.norm(Matrix.subtract(l2, l1));
            length /= tube_length;
            double[] orientation = Matrix.normalize(Matrix.subtract(l2, l1));
            double[] p2 = Matrix.add(l1, Matrix.scalarMult(length, orientation));

            if(length < 0)
                p2 = l1;
            if(length > Matrix.norm(Matrix.subtract(l2, l1)))
                p2 = l2;

            double[] line = subtract(p2, p1);
            double distance = norm(line);

            double p_2 = norm(subtract(p2, l1)) / norm(Matrix.subtract(l2, l1));

            if(distance < r1 + r2){
                double overlap = Math.abs(distance - (r1 + r2));

                double k = 70;
                double[] normalized_line = normalize(line);
                double k_overlap = k * overlap;

                double[] f1 = Matrix.scalarMult(-k_overlap, normalized_line);
                double[] f2_a = Matrix.scalarMult((1 - p_2) * k_overlap, normalized_line);
                double[] f2_b = Matrix.scalarMult(p_2 * k_overlap, normalized_line);

               // drawer.addLine(p1, p2, Color.RED);
                other_geometry.applyForce(f2_a);
                other_paired_geometry.applyForce(f2_b);
                force = Matrix.add(force, f1);
            }

        }
        return force;
    }

    public double[] collideSphereTubeTwo(Geometry other_geometry, Geometry geometry){
        double[] force = Maths.generateEmpty3DVector();

        // loop through all bonds of this geometry
        for(PhysicalBond bond : geometry.getPhysicalBonds()){
            if(!bond.isBondOfType("internal_bond"))
                continue;

            // get the bond partner
            Geometry paired_geometry = bond.getOppositeGeometry(geometry);

            if(geometry.getId() <= paired_geometry.getId())
                continue;

            /*
            if(bond.body_type.equals("segmented")){

                // calculate any force from this neighbour
                double[] force_pair = geometry.getForceOn(other_geometry);

                // FORCE
                other_geometry.applyForce(Maths.negativeMatrix(force_pair));

                // PRESSURE
                double pressure = Matrix.norm(force_pair);
                geometry.addPressure(pressure);
                other_geometry.addPressure(pressure);

                double[] force_pair_2 = paired_geometry.getForceOn(other_geometry);
                // FORCE
                paired_geometry.applyForce(Maths.negativeMatrix(force_pair_2));

                // PRESSURE
                pressure = Matrix.norm(force_pair_2);
                geometry.addPressure(pressure);
                paired_geometry.addPressure(pressure);
                force = Matrix.add(force, Matrix.add(force_pair, force_pair_2));
                continue;
            }*/

            double[] p1 = other_geometry.getMassLocation();
            double[] l1 = geometry.getMassLocation();
            double[] l2 = paired_geometry.getMassLocation();

            double r1 = geometry.getRadius();
            double r2 = other_geometry.getRadius();

            double length = Matrix.dot(Matrix.subtract(p1, l1), Matrix.subtract(l2, l1));
            double tube_length = Matrix.norm(Matrix.subtract(l2, l1));
            length /= tube_length;
            double[] orientation = Matrix.normalize(Matrix.subtract(l2, l1));
            double[] p2 = Matrix.add(l1, Matrix.scalarMult(length, orientation));

            if(length < 0)
                p2 = l1;
            if(length > Matrix.norm(Matrix.subtract(l2, l1)))
                p2 = l2;


            double[] line = subtract(p2, p1);
            double distance = norm(line);

            double p_2 = norm(subtract(p2, l1)) / norm(Matrix.subtract(l2, l1));

            if(distance < r1 + r2){
                double overlap = Math.abs(distance - (r1 + r2));

                double k = 70;
                double[] normalized_line = normalize(line);
                double k_overlap = k * overlap;

                double[] f1 = Matrix.scalarMult(-k_overlap, normalized_line);
                double[] f2_a = Matrix.scalarMult((1 - p_2) * k_overlap, normalized_line);
                double[] f2_b = Matrix.scalarMult(p_2 * k_overlap, normalized_line);

                // drawer.addLine(p1, p2, Color.RED); * k_overlap, normalized_line);
                other_geometry.applyForce(f1);
                paired_geometry.applyForce(f2_b);
                force = Matrix.add(force, f2_a);
            }

        }
        return force;
    }


    /** Collide a Sphere and a Sphere **/
    public double[] collideSphereSphere(Geometry sphere1, Geometry sphere2){
        if(!sphere2.isGeometric())
            return new double[]{0.0, 0.0, 0.0};

        // calculate any force from this neighbour
        double[] force_pair = sphere2.getForceOn(sphere1);

        // FORCE
        sphere2.applyForce(Maths.negativeMatrix(force_pair));

        // PRESSURE
        double pressure = Matrix.norm(force_pair);
        sphere1.addPressure(pressure);
        sphere2.addPressure(pressure);

        return force_pair;
    }

    /** Calculate the collision between two Tube sections **/
    public double[] tubeCollision(Geometry g1_a, Geometry g1_b, Geometry g2_a, Geometry g2_b){
        double r1 = g1_a.getRadius();
        double r2 = g2_a.getRadius();

        double[] u = subtract(g1_b.getMassLocation(), g1_a.getMassLocation());
        double[] v = subtract(g2_b.getMassLocation(), g2_a.getMassLocation());
        double[] w = subtract(g1_a.getMassLocation(), g2_a.getMassLocation());
        double a = dot(u, u);         // always >= 0
        double b = dot(u, v);
        double c = dot(v, v);         // always >= 0
        double d = dot(u, w);
        double e = dot(v, w);
        double D = (a * c) - (b * b);        // always >= 0
        double sc, sN, sD = D;       // sc = sN / sD, default sD = D >= 0
        double tc, tN, tD = D;       // tc = tN / tD, default tD = D >= 0

        double SMALL_NUM = 0.000001;

        // compute the line parameter_map of the two closest points
        if(D < SMALL_NUM){ // the lines are almost parallel
            sN = 0.0;         // force using point P0 on segment S1
            sD = 1.0;         // to prevent possible division by 0.0 later
            tN = e;
            tD = c;
        }else{                 // get the closest points on the infinite lines
            sN = ((b * e) - (c * d));
            tN = ((a * e) - (b * d));
            if(sN < 0.0){        // sc < 0 => the s=0 edge is visible
                sN = 0.0;
                tN = e;
                tD = c;
            }else if(sN > sD){  // sc > 1  => the s=1 edge is visible
                sN = sD;
                tN = e + b;
                tD = c;
            }
        }

        if(tN < 0.0){            // tc < 0 => the t=0 edge is visible
            tN = 0.0;
            // recompute sc for this edge
            if(-d < 0.0)
                sN = 0.0;
            else if(-d > a)
                sN = sD;
            else{
                sN = -d;
                sD = a;
            }
        }else if(tN > tD){      // tc > 1  => the t=1 edge is visible
            tN = tD;
            // recompute sc for this edge
            if((-d + b) < 0.0)
                sN = 0;
            else if((-d + b) > a)
                sN = sD;
            else{
                sN = (-d + b);
                sD = a;
            }
        }
        // finally do the division to get sc and tc
        sc = (Math.abs(sN) < SMALL_NUM ? 0.0 : sN / sD);
        tc = (Math.abs(tN) < SMALL_NUM ? 0.0 : tN / tD);

        // get the difference of the two closest points
        double[] c1 = add(w, scalarMult(sc, u));
        double[] c2 = scalarMult(tc, v);
        double[] p1 = add(g2_a.getMassLocation(), c1);
        double[] p2 = add(g2_a.getMassLocation(), c2);
        double[] line = subtract(c2, c1);
        double p_1 = norm(subtract(p1, g1_a.getMassLocation())) / norm(u);
        double p_2 = norm(subtract(p2, g2_a.getMassLocation())) / norm(v);
        double distance = norm(line);

        double[] force = Maths.generateEmpty3DVector();
        if(distance < r1 + r2){
            double overlap = Math.abs(distance - (r1 + r2));

            double k = 70;
            double[] normalized_line = normalize(line);
            double k_overlap = k * overlap;

            double[] f1_a = Matrix.scalarMult(-(1 - p_1) * k_overlap, normalized_line);
            double[] f1_b = Matrix.scalarMult(-p_1 * k_overlap, normalized_line);
            double[] f2_a = Matrix.scalarMult((1 - p_2) * k_overlap, normalized_line);
            double[] f2_b = Matrix.scalarMult(p_2 * k_overlap, normalized_line);

            g1_b.applyForce(f1_b);
            g2_a.applyForce(f2_a);
            g2_b.applyForce(f2_b);
            force = f1_a;
        }
        return force;
    }



    ////////////////////////////////////////////////////////////
    ////////////     Deserialising/loading          ////////////
    ////////////////////////////////////////////////////////////

    @Override
    public void parseJSONParameters(JSONObject force_data){

    }

    @Override
    public void deserialize(DataInputStream is) throws IOException{

    }

    @Override
    public void serialize(DataOutputStream os) throws IOException{

    }
}
