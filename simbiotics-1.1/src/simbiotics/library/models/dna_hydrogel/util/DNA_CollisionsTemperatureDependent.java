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

package simbiotics.library.models.dna_hydrogel.util;

import cx3dp.utilities.Matrix;
import simbiotics.core.objects.PhysicalBond;
import simbiotics.core.objects.PhysicalForce;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.plugs.base.Agent;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.drawers.CollisionLineDrawer;
import simbiotics.utils.json.JSONObject;
import simbiotics.utils.maths.Maths;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static cx3dp.utilities.Matrix.*;

/**
 * Created by jonny on 12/07/15.
 */
public class DNA_CollisionsTemperatureDependent extends PhysicalForce {

    public double range = 5;
    public double k = 50;
    CollisionLineDrawer drawer;

    ////////////////////////////////////////////////////////////
    ////////////         Constructors               ////////////
    ////////////////////////////////////////////////////////////

    public DNA_CollisionsTemperatureDependent(){
        super("collisions");
    }
    public DNA_CollisionsTemperatureDependent(double range){
        super("collisions");
        this.range = range;
    }
    public DNA_CollisionsTemperatureDependent(String id){
        super(id);
    }
    public DNA_CollisionsTemperatureDependent(CollisionLineDrawer drawer){
        this();
        this.drawer = drawer;
    }
    public DNA_CollisionsTemperatureDependent getCopy(){
        return new DNA_CollisionsTemperatureDependent(range);
    }


    ////////////////////////////////////////////////////////////
    ////////////    Temperature dependent force     ////////////
    ////////////////////////////////////////////////////////////

    public double getCollisionForce(){
        return k * World.getInstance().getTemperature();
    }

    ////////////////////////////////////////////////////////////
    ////////////       Force calculations           ////////////
    ////////////////////////////////////////////////////////////

    public double[] getForce(Geometry geometry){
        double[] force = Maths.generateEmpty3DVector();
        Agent agent = geometry.getAgent();

        // LOOP THROUGH ALL NEIGHBOURS
        for(PhysicalNode neighbour : geometry.getNeighboringPhysicalNodes(range)){
            Geometry other_geometry = (Geometry) neighbour;

            if(geometry.getId() <= other_geometry.getId())
                continue;
            Agent other_agent = other_geometry.getAgent();


            if(agent.getID() == other_agent.getID()){
                force = Matrix.add(force, collideSelf(geometry, other_geometry));
                continue;
            }

           // if(agent.getBody().getBodyType().equals("singular"))
           //     drawer.addLine(geometry.getMassLocation(), other_geometry.getMassLocation(), Color.GRAY);

          //System.out.println("agent: " + agent.getBody().getBodyType() + "\tother: " + other_agent.getBody().getBodyType() + "\n");
            if(agent.getBody().getBodyType().equals("extended")){
                if(other_agent.getBody().getBodyType().equals("extended"))
                    force = Matrix.add(force, collideExtendedExtended(geometry, other_geometry));

                if(other_agent.getBody().getBodyType().equals("singular"))
                    force = Matrix.add(force, collideExtendedSingular(geometry, other_geometry));

            }

            if(agent.getBody().getBodyType().equals("singular")){
                if(other_agent.getBody().getBodyType().equals("extended"))
                    force = Matrix.add(force, collideSingularExtended(geometry, other_geometry));

                if(other_agent.getBody().getBodyType().equals("singular"))
                    force = Matrix.add(force, collideSingularSingular(geometry, other_geometry));

            }
        }
        return force;
    }


    public double[] collideSelf(Geometry geometry, Geometry other_geometry){
        double[] force = Maths.generateEmpty3DVector();

        boolean collided = false;

        // IF BOTH GEOMETRIES ARE PART OF THE SAME SEGMENT, THEN JUST COLLIDE AS SPHERES
        for(PhysicalBond bond : geometry.getPhysicalBonds()){
            if(!bond.isBondOfType("internal_bond") && !bond.isBondOfType("internal_branching_bond"))
                continue;

            // get the bond partner
            Geometry paired_geometry = bond.getOppositeGeometry(geometry);
            if(geometry.getId() <= paired_geometry.getId())
                continue;

            if(other_geometry.getId() == paired_geometry.getId()){
               // force = Matrix.add(force, collideSphereSphere(geometry, other_geometry));

                double[] p1 = geometry.getMassLocation();
                double[] p2 = other_geometry.getMassLocation();
                double r1 = geometry.getRadius();
                double r2 = other_geometry.getRadius();
                double[] line = subtract(p2, p1);
                double distance = norm(line);


                if(distance < r1 + r2){
                    double overlap = Math.abs(distance - (r1 + r2));

                    double[] normalized_line = normalize(line);
                    double k_overlap = getCollisionForce() * overlap;

                    double[] f1 = Matrix.scalarMult(-k_overlap, normalized_line);

                    force = Matrix.add(force, f1);
                }

                collided = true;
            }
        }

        // IF THEY ARE NOT PART OF THE SAME SEGMENT, GET THEIR TWO RESPECTIVE SEGMENTS
        if(!collided){
            for(PhysicalBond bond : geometry.getPhysicalBonds()){
                if(!bond.isBondOfType("internal_bond") && !bond.isBondOfType("internal_branching_bond"))
                    continue;

                // get the bond partner
                Geometry paired_geometry = bond.getOppositeGeometry(geometry);
                if(geometry.getId() <= paired_geometry.getId())
                    continue;

                for(PhysicalBond other_bond : other_geometry.getPhysicalBonds()){
                    if(!other_bond.isBondOfType("internal_bond") && !other_bond.isBondOfType("internal_branching_bond"))
                        continue;
                    Geometry other_paired_geometry = other_bond.getOppositeGeometry(other_geometry);
                    if(other_geometry.getId() <= other_paired_geometry.getId())
                        continue;
                    if(areSegmentsOverlapping(geometry, paired_geometry, other_geometry, other_paired_geometry))
                        continue;
                    //if(areSegmentsDirectlyConnected(geometry, paired_geometry, other_geometry, other_paired_geometry))
                     //   continue;

                    if(bond.bond_geometry.equals("tubular")){
                        if(other_bond.bond_geometry.equals("tubular")){
                            force = Matrix.add(force, tubeCollision(geometry, paired_geometry, other_geometry, other_paired_geometry));
                        }
                        else if(other_bond.bond_geometry.equals("segmented")){
                            force = add(force, collideSphereTubeTwo(other_geometry, geometry, paired_geometry));
                            force = add(force, collideSphereTubeTwo(other_paired_geometry, geometry, paired_geometry));
                        }
                    }


                    if(bond.bond_geometry.equals("segmented")){
                        if(other_bond.bond_geometry.equals("tubular")){
                            force = add(force, collideSphereTube(geometry, other_geometry, other_paired_geometry));
                            paired_geometry.applyForce(collideSphereTube(paired_geometry, other_geometry, other_paired_geometry));
                        }
                        else if(other_bond.bond_geometry.equals("segmented")){
                            force = add(force, collideSphereSphere(geometry, other_geometry));
                            force = add(force, collideSphereSphere(geometry, other_paired_geometry));
                            paired_geometry.applyForce(collideSphereSphere(paired_geometry, other_geometry));
                            paired_geometry.applyForce(collideSphereSphere(paired_geometry, other_paired_geometry));
                        }
                    }
                }
            }
        }

        return force;
    }

    public boolean areSegmentsOverlapping(Geometry geometry, Geometry paired_geometry, Geometry other_geometry, Geometry other_paired_geometry){

        // check that the segment doesn't have a common end
        if(other_paired_geometry.getId() == geometry.getId())
            return true;
        if(paired_geometry.getId() == other_paired_geometry.getId())
            return true;
        if(paired_geometry.getId() == other_geometry.getId())
            return true;
        return false;
    }

    /** Checks if two segments (sections) have either a common end, or have a common bond between them **/
    public boolean areSegmentsDirectlyConnected(Geometry geometry, Geometry paired_geometry, Geometry other_geometry, Geometry other_paired_geometry){

        // check that the segment doesn't have a common bond between them
        // first check this geometry bonds
        for(PhysicalBond bond : geometry.getPhysicalBonds()){
            // check if it has a common bond with the other geometry
            for(PhysicalBond other_bond : other_geometry.getPhysicalBonds()){
                if(bond.getOppositeGeometry(geometry).getId() == other_bond.getOppositeGeometry(other_geometry).getId())
                    return true;
            }
            // check if it has a common bond with the other paired geometry
            for(PhysicalBond other_paired_bond : other_paired_geometry.getPhysicalBonds()){
                if(bond.getOppositeGeometry(geometry).getId() == other_paired_bond.getOppositeGeometry(other_paired_geometry).getId())
                    return true;
            }
        }
        // second check the paired geometry bonds
        for(PhysicalBond paired_bond : paired_geometry.getPhysicalBonds()){
            // check if it has a common bond with the other geometry
            for(PhysicalBond other_bond : other_geometry.getPhysicalBonds()){
                if(paired_bond.getOppositeGeometry(paired_geometry).getId() == other_bond.getOppositeGeometry(other_geometry).getId())
                    return true;
            }
            // check if it has a common bond with the other paired geometry
            for(PhysicalBond other_paired_bond : other_paired_geometry.getPhysicalBonds()){
                if(paired_bond.getOppositeGeometry(paired_geometry).getId() == other_paired_bond.getOppositeGeometry(other_paired_geometry).getId())
                    return true;
            }
        }
        return false;
    }

    /** Collide a Tube with a Tube **/
    public double[] collideExtendedExtended(Geometry geometry, Geometry other_geometry){
        double[] force = Maths.generateEmpty3DVector();

        // loop through all bonds of this geometry
        for(PhysicalBond bond : geometry.getPhysicalBonds()){
            if(!bond.isBondOfType("internal_bond") && !bond.isBondOfType("internal_branching_bond"))
                continue;

            // get the bond partner
            Geometry paired_geometry = bond.getOppositeGeometry(geometry);
            if(geometry.getId() <= paired_geometry.getId())
                continue;

            if(other_geometry.getId() == paired_geometry.getId())
                continue;

            for(PhysicalBond other_bond : other_geometry.getPhysicalBonds()){
                if(!other_bond.isBondOfType("internal_bond") && !other_bond.isBondOfType("internal_branching_bond"))
                    continue;
                Geometry other_paired_geometry = other_bond.getOppositeGeometry(other_geometry);
                if(other_geometry.getId() <= other_paired_geometry.getId())
                    continue;

                if(bond.bond_geometry.equals("tubular")){
                    if(other_bond.bond_geometry.equals("tubular")){
                        force = Matrix.add(force, tubeCollision(geometry, paired_geometry, other_geometry, other_paired_geometry));
                    }
                    else if(other_bond.bond_geometry.equals("segmented")){
                        force = add(force, collideSphereTubeTwo(other_geometry, geometry, paired_geometry));
                        force = add(force, collideSphereTubeTwo(other_paired_geometry, geometry, paired_geometry));
                    }
                }


                if(bond.bond_geometry.equals("segmented")){
                    if(other_bond.bond_geometry.equals("tubular")){
                        force = add(force, collideSphereTube(geometry, other_geometry, other_paired_geometry));
                        paired_geometry.applyForce(collideSphereTube(paired_geometry, other_geometry, other_paired_geometry));
                    }
                    else if(other_bond.bond_geometry.equals("segmented")){
                        force = add(force, collideSphereSphere(geometry, other_geometry));
                        force = add(force, collideSphereSphere(geometry, other_paired_geometry));
                        paired_geometry.applyForce(collideSphereSphere(paired_geometry, other_geometry));
                        paired_geometry.applyForce(collideSphereSphere(paired_geometry, other_paired_geometry));
                    }
                }
            }
        }
        return force;
    }

    /** Collide a Sphere with a Tube **/
    public double[] collideSingularExtended(Geometry geometry, Geometry other_geometry){
        double[] force = Maths.generateEmpty3DVector();

        // loop through all bonds of this geometry
        for(PhysicalBond bond : other_geometry.getPhysicalBonds()){

            if(!bond.isBondOfType("internal_bond") && !bond.isBondOfType("internal_branching_bond"))
                continue;

            // get the bond partner
            Geometry other_paired_geometry = bond.getOppositeGeometry(other_geometry);

            //if(other_geometry.getId() <= other_paired_geometry.getId())
             //   continue;



            if(bond.bond_geometry.equals("tubular")){
                double[] p1 = geometry.getMassLocation();
                double[] l1 = other_geometry.getMassLocation();
                double[] l2 = other_paired_geometry.getMassLocation();

                double r1 = geometry.getRadius();
                double r2 = other_geometry.getRadius();

                double[] tube = Matrix.subtract(l2, l1);
                double length = Matrix.dot(Matrix.subtract(p1, l1), tube);
                double tube_length = Matrix.norm(tube);
                length /= tube_length;
                double[] orientation = Matrix.normalize(tube);
                double[] p2 = Matrix.add(l1, Matrix.scalarMult(length, orientation));

                if(length < 0)
                    p2 = l1;
                if(length > tube_length)
                    p2 = l2;
                double[] line = subtract(p2, p1);
                double distance = norm(line);

                double p_2 = norm(subtract(p2, l1)) / norm(Matrix.subtract(l2, l1));

       //         drawer.addLine(p1, p2, Color.GREEN);
                if(distance < r1 + r2){
                    double overlap = Math.abs(distance - (r1 + r2));

                    double[] normalized_line = normalize(line);
                    double k_overlap = getCollisionForce() * overlap;

                    double[] f1 = Matrix.scalarMult(-k_overlap, normalized_line);
                    double[] f2_a = Matrix.scalarMult((1 - p_2) * k_overlap, normalized_line);
                    double[] f2_b = Matrix.scalarMult(p_2 * k_overlap, normalized_line);

                    // drawer.addLine(p1, p2, Color.RED);
                    other_geometry.applyForce(f2_a);
                    other_paired_geometry.applyForce(f2_b);
                    force = Matrix.add(force, f1);
                }
            }


            if(bond.bond_geometry.equals("segmented")){
                force = Matrix.add(force, collideSphereSphere(geometry, other_geometry));
                force = Matrix.add(force, collideSphereSphere(geometry, other_paired_geometry));

            }

        }
        return force;
    }

    public double[] collideExtendedSingular(Geometry geometry, Geometry other_geometry){
        double[] force = Maths.generateEmpty3DVector();

        // loop through all bonds of this geometry
        for(PhysicalBond bond : geometry.getPhysicalBonds()){
            if(!bond.isBondOfType("internal_bond") && !bond.isBondOfType("internal_branching_bond"))
                continue;

            // get the bond partner
            Geometry paired_geometry = bond.getOppositeGeometry(geometry);

            //if(geometry.getId() <= paired_geometry.getId())
            //    continue;

            if(bond.bond_geometry.equals("tubular")){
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

                    double[] normalized_line = normalize(line);
                    double k_overlap = getCollisionForce() * overlap;

                    double[] f1 = Matrix.scalarMult(-k_overlap, normalized_line);
                    double[] f2_a = Matrix.scalarMult((1 - p_2) * k_overlap, normalized_line);
                    double[] f2_b = Matrix.scalarMult(p_2 * k_overlap, normalized_line);

                    other_geometry.applyForce(f1);
                    paired_geometry.applyForce(f2_b);
                    force = Matrix.add(force, f2_a);
                }
            }
            else if(bond.bond_geometry.equals("segmented")){
                force = Matrix.add(force, collideSphereSphere(geometry, other_geometry));
                paired_geometry.applyForce(collideSphereSphere(paired_geometry, other_geometry));
            }

        }
        return force;

    }

    public double[] collideSingularSingular(Geometry geometry, Geometry other_geometry){
        return collideSphereSphere(geometry, other_geometry);
    }

    /** Collide a Sphere with a Tube **/
    public double[] collideSphereTube(Geometry geometry, Geometry other_geometry, Geometry other_paired_geometry){
        double[] force = Maths.generateEmpty3DVector();

        /*if(other_geometry.getId() <= other_paired_geometry.getId())
            return force;*/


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

            double[] normalized_line = normalize(line);
            double k_overlap = getCollisionForce() * overlap;

            double[] f1 = Matrix.scalarMult(-k_overlap, normalized_line);
            double[] f2_a = Matrix.scalarMult((1 - p_2) * k_overlap, normalized_line);
            double[] f2_b = Matrix.scalarMult(p_2 * k_overlap, normalized_line);

            // drawer.addLine(p1, p2, Color.RED);
            other_geometry.applyForce(f2_a);
            other_paired_geometry.applyForce(f2_b);
            force = Matrix.add(force, f1);
        }
        return force;
    }

    public double[] collideSphereTubeTwo(Geometry other_geometry, Geometry geometry, Geometry paired_geometry){
        double[] force = Maths.generateEmpty3DVector();

        /*if(geometry.getId() <= paired_geometry.getId())
            return force;*/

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

            double[] normalized_line = normalize(line);
            double k_overlap = getCollisionForce() * overlap;

            double[] f1 = Matrix.scalarMult(-k_overlap, normalized_line);
            double[] f2_a = Matrix.scalarMult((1 - p_2) * k_overlap, normalized_line);
            double[] f2_b = Matrix.scalarMult(p_2 * k_overlap, normalized_line);

            // drawer.addLine(p1, p2, Color.RED); * k_overlap, normalized_line);
            other_geometry.applyForce(f1);
            paired_geometry.applyForce(f2_b);
            force = Matrix.add(force, f2_a);
        }
        return force;
    }


    /** Collide a Sphere and a Sphere **/
    public double[] collideSphereSphere(Geometry geometry, Geometry other_geometry){

        // calculate any force from this neighbour
        double[] force_pair = calculateForce(geometry.getMassLocation(), geometry.getRadius(), other_geometry.getMassLocation(), other_geometry.getRadius());

        // FORCE
        geometry.applyForce(force_pair);
        other_geometry.applyForce(Maths.negativeMatrix(force_pair));

        // PRESSURE
        double pressure = Matrix.norm(force_pair);
        geometry.addPressure(pressure);
        other_geometry.addPressure(pressure);

        return force_pair;
    }

    /** Calculate the force on a sphere at position 'p1' of radius 'r1', by a sphere at position 'p2' of radius 'r2' **/
    public double[] calculateForce(double[] p1, double r1, double[] p2, double r2){
        double[] line = subtract(p2, p1);
        double distance = norm(line);

        if(distance >= r1 + r2)
            return Maths.generateEmpty3DVector();

        double overlap = Math.abs(distance - (r1 + r2));

        double[] normalized_line = normalize(line);
        double k_overlap = getCollisionForce() * overlap;

        return Matrix.scalarMult(-k_overlap, normalized_line);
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
