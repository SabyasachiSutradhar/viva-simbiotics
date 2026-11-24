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

import java.awt.*;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;

import static cx3dp.utilities.Matrix.*;

/**
 * Created by jonny on 12/07/15.
 */
public class GeometricCollisions extends PhysicalForce {

    public CollisionLineDrawer drawer;
    private ArrayList<Geometry> collision_partners;

    /**
     * Constructors
     **/
    public GeometricCollisions(){
        super("collisions");
    }

    public GeometricCollisions(CollisionLineDrawer drawer){
        super("collisions");
        this.drawer = drawer;
    }

    public GeometricCollisions(String id){
        super(id);
    }

    public GeometricCollisions getCopy(){
        return new GeometricCollisions();
    }

    /**
     * Get the force of gravity
     **/
    public double[] getForceSegmented(Geometry geometry){
        double[] force = Maths.generateEmpty3DVector();

        return force;
    }

    public double[] getForce(Geometry geometry){
        double[] force = Maths.generateEmpty3DVector();
        Agent agent = geometry.getAgent();

        if(agent.getBody().getBodyType().equals("segmented")){
            for(PhysicalNode neighbour : geometry.getNeighboringPhysicalNodes(10)){
                Geometry other_geometry = (Geometry) neighbour;

                if(geometry.getId() <= other_geometry.getId())
                    continue;

                Agent other_agent = other_geometry.getAgent();

                if(other_agent.getBody().getBodyType().equals("segmented")){

                    if(!other_geometry.isGeometric())
                        continue;


                    // calculate any force from this neighbour
                    double[] force_pair = other_geometry.getForceOn(geometry);

                    // FORCE
                    force = Matrix.add(force, force_pair);
                    other_geometry.applyForce(Maths.negativeMatrix(force_pair));

                    // PRESSURE
                    double pressure = Matrix.norm(force_pair);
                    geometry.addPressure(pressure);
                    other_geometry.addPressure(pressure);

                }else if(other_agent.getBody().getBodyType().equals("tubular")){

                    // loop through all bonds of this geometry
                    for(PhysicalBond bond : other_geometry.getPhysicalBonds()){
                        if(!bond.isBondOfType("internal_bond"))
                            continue;

                        System.out.println("1");
                        // get the bond partner
                        Geometry other_paired_geometry = bond.getOppositeGeometry(other_geometry);
                        if(other_geometry.getId() <= other_paired_geometry .getId())
                            continue;

                        double[] p1 = geometry.getMassLocation();
                        double[] l1 = other_geometry.getMassLocation();
                        double[] l2 = other_paired_geometry.getMassLocation();

                        double r1 = geometry.getRadius();
                        double r2 = other_geometry.getRadius();

                        drawer.addLine(p1, l1, Color.BLUE);
                        drawer.addLine(l2, l1, Color.BLUE);
                        double length = Matrix.dot(Matrix.subtract(p1, l1), Matrix.subtract(l2, l1));

                        double[] orientation = Matrix.normalize(Matrix.subtract(l2, l1));

                        double[] p2 = Matrix.add(l1, Matrix.scalarMult(length, orientation));


                        //if(length < 0)
                       //     p2 = l1;
                        //if(length > Matrix.norm(Matrix.subtract(l2, l1)))
                        //    p2 = l2;

                        drawer.addLine(p1, p2, Color.RED);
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

                            other_geometry.applyForce(f2_a);
                            other_paired_geometry.applyForce(f2_b);
                            force = Matrix.add(force, f1);
                        }

                    }

                }

            }
        }else if(agent.getBody().getBodyType().equals("tubular")){
            for(PhysicalNode neighbour : geometry.getNeighboringPhysicalNodes(10)){
                Geometry other_geometry = (Geometry) neighbour;

                if(geometry.getId() <= other_geometry.getId())
                    continue;

                Agent other_agent = other_geometry.getAgent();

                if(other_agent.getBody().getBodyType().equals("segmented")){

                    for(PhysicalBond bond : geometry.getPhysicalBonds()){
                        if(!bond.isBondOfType("internal_bond"))
                            continue;

                        System.out.println("2");
                        // get the bond partner
                        Geometry paired_geometry = bond.getOppositeGeometry(geometry);
                        if(geometry.getId() <= paired_geometry.getId())
                            continue;

                        double[] p1 = other_geometry.getMassLocation();
                        double[] l1 = geometry.getMassLocation();
                        double[] l2 = paired_geometry.getMassLocation();

                        double r1 = geometry.getRadius();
                        double r2 = other_geometry.getRadius();

                        double[] segment = Matrix.subtract(l2, l1);

                        drawer.addLine(p1, l1, Color.BLUE);
                        drawer.addLine(l2, l1, Color.BLUE);
                        double length = Matrix.dot(Matrix.subtract(p1, l1), segment);
                        double[] orientation = Matrix.normalize(segment);

                        double[] p2 = Matrix.add(l1, Matrix.scalarMult(length, orientation));


                        //if(length < 0)
                        //    p2 = l1;
                        //if(length > Matrix.norm(Matrix.subtract(l2, l1)))
                        //    p2 = l2;

                        drawer.addLine(p1, p2, Color.RED);
                        double[] line = subtract(p2, p1);
                        double distance = norm(line);

                        double p_2 = norm(subtract(p2, l1)) / norm(segment);

                        if(distance < r1 + r2){
                            double overlap = Math.abs(distance - (r1 + r2));

                            double k = 70;
                            double[] normalized_line = normalize(line);
                            double k_overlap = k * overlap;

                            double[] f1 = Matrix.scalarMult(-k_overlap, normalized_line);
                            double[] f2_a = Matrix.scalarMult((1 - p_2) * k_overlap, normalized_line);
                            double[] f2_b = Matrix.scalarMult(p_2 * k_overlap, normalized_line);

                            other_geometry.applyForce(f1);
                            paired_geometry.applyForce(f2_b);
                            force = Matrix.add(force, f2_a);
                        }

                    }


                }else if(other_agent.getBody().getBodyType().equals("tubular")){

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
                            force = Matrix.add(force, segmentCollision(geometry, paired_geometry, other_geometry, other_paired_geometry));

                        }
                    }
                }
            }
        }
        return force;
    }

    public double[] getForceTubular(Geometry geometry){
        double[] force = Maths.generateEmpty3DVector();

        // loop through all bonds of this geometry
        for(PhysicalBond bond : geometry.getPhysicalBonds()){
            if(!bond.isBondOfType("internal_bond"))
                continue;

            // get the bond partner
            Geometry paired_geometry = bond.getOppositeGeometry(geometry);
            if(geometry.getId() <= paired_geometry.getId())
                continue;

            // loop through all neighbours of this geometry
            for(PhysicalNode neighbour : geometry.getNeighboringPhysicalNodes(10)){
                Geometry other_geometry = (Geometry) neighbour;
                if(other_geometry.getId() == paired_geometry.getId())
                    continue;
                if(geometry.getId() <= other_geometry.getId())
                    continue;

                for(PhysicalBond other_bond : other_geometry.getPhysicalBonds()){
                    if(!other_bond.isBondOfType("internal_bond"))
                        continue;
                    Geometry other_paired_geometry = other_bond.getOppositeGeometry(other_geometry);
                    if(other_geometry.getId() <= other_paired_geometry.getId())
                        continue;

                    force = Matrix.add(force, segmentCollision(geometry, paired_geometry, other_geometry, other_paired_geometry));
                }
            }
        }
        return force;
    }

    public double[] segmentCollision(Geometry g1_a, Geometry g1_b, Geometry g2_a, Geometry g2_b){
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


    public double[] getForceOld(Geometry geometry){
        double[] force_total = {0.0, 0.0, 0.0};

        // for each neighbour
        for(PhysicalNode neighbour : geometry.getNeighboringPhysicalNodes(4)){

            // check this neighbour is a physical object
            Geometry other_geometry = (Geometry) neighbour;

            if(geometry.getId() < other_geometry.getId())
                continue;

            if(!other_geometry.isGeometric())
                continue;

            Agent agent_a = geometry.getAgent();
            Agent agent_b = other_geometry.getAgent();

            ArrayList<Geometry> full_body_a = agent_a.getFullBody();
            ArrayList<Geometry> full_body_b = agent_b.getFullBody();

            for(int i = 0; i < full_body_a.size() - 1; i++){
                for(int j = 0; j < full_body_b.size() - 1; j++){

                    Geometry a_i = full_body_a.get(i);
                    Geometry a_i1 = full_body_a.get(i + 1);
                    Geometry b_j = full_body_b.get(j);
                    Geometry b_j1 = full_body_b.get(j + 1);

                    double r1 = a_i.getRadius();
                    double r2 = b_j.getRadius();
                    double[] u = subtract(a_i1.getMassLocation(), a_i.getMassLocation());
                    double[] v = subtract(b_j1.getMassLocation(), b_j.getMassLocation());
                    double[] w = subtract(a_i.getMassLocation(), b_j.getMassLocation());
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
                    double[] line = subtract(c2, c1);

                    //drawer.addLine(capsule1.getPointA(), capsule2.getPointB(), Color.GREEN);
                    //drawer.addLine(capsule1.getPointB(), capsule2.getPointA(), Color.GREEN);

                    double[] p1 = add(b_j.getMassLocation(), c1);
                    double[] p2 = add(b_j.getMassLocation(), c2);

                    double p_1 = norm(subtract(p1, a_i.getMassLocation())) / norm(u);
                    double p_2 = norm(subtract(p2, b_j.getMassLocation())) / norm(v);
                    double distance = norm(line);


                    if(distance < r1 + r2){
                        double overlap = Math.abs(distance - (r1 + r2));

                        System.out.println("overlap: " + overlap);
                        double k = 70;

                        double[] norm_of_line = normalize(line);
                        double k_overlap = k * overlap;

                        double[] f_a_i = Matrix.scalarMult(-(1 - p_1) * k_overlap, norm_of_line);
                        double[] f_a_i1 = Matrix.scalarMult(-p_1 * k_overlap, norm_of_line);
                        double[] f_b_j = Matrix.scalarMult((1 - p_2) * k_overlap, norm_of_line);
                        double[] f_b_j1 = Matrix.scalarMult(p_2 * k_overlap, norm_of_line);
                        System.out.println("f_a_");

                        a_i.applyForce(f_a_i);
                        a_i1.applyForce(f_a_i1);
                        b_j.applyForce(f_b_j);
                        b_j1.applyForce(f_b_j1);

                    }
                }

            }
        }

        // return the overall collision forces acting on it
        return force_total;
    }

    /**
     * Get a copy of this gravity component
     **/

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
