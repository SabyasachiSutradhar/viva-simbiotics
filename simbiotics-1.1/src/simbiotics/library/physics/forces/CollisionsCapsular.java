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
import simbiotics.library.morphologies.CapsularBody;
import simbiotics.utils.json.JSONObject;
import simbiotics.core.objects.PhysicalBond;
import simbiotics.core.objects.PhysicalForce;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.visualisation.graphics.drawers.CollisionLineDrawer;
import simbiotics.utils.maths.Maths;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static cx3dp.utilities.Matrix.*;

/**
 * Created by jonny on 12/07/15.
 */
public class CollisionsCapsular extends PhysicalForce {

    private CollisionLineDrawer drawer;
    public double max_range = 10;

    /** Constructors and copy **/
    public CollisionsCapsular() {
        super("collisions_extended");
    }
    public CollisionsCapsular(double max_range) {
        super("collisions_extended");
        this.max_range = max_range;
    }
    public CollisionsCapsular(CollisionLineDrawer drawer) {
        super("collisions_extended");
        this.drawer = drawer;
    }
    public CollisionsCapsular(String id) {
        super(id);
    }
    public CollisionsCapsular getCopy() {
        return new CollisionsCapsular();
    }

    /** Get the force of collisions on a given geometry **/
    public double[] getForce(Geometry geometry){

        double[] force = Maths.generateEmpty3DVector();

        // loop through all bonds of this geometry
        for(PhysicalBond bond : geometry.getPhysicalBonds()){
            if(!bond.isBondOfType("internal_bond"))
                continue;

            // get the bond partner
            Geometry paired_geometry = bond.getOppositeGeometry(geometry);
            if(geometry.getId() < paired_geometry.getId())
                continue;

            CapsularBody body = (CapsularBody)geometry.getAgent().getBody();

            // loop through all neighbours of this geometry
            for(PhysicalNode neighbour : geometry.getNeighboringPhysicalNodes(body.getLength() + body.getRadius() + (max_range /2))){
                Geometry other_geometry = (Geometry)neighbour;
                if(geometry.getId() < other_geometry.getId())
                    continue;
                if(other_geometry.getId() == paired_geometry.getId())
                    continue;

                for(PhysicalBond other_bond : other_geometry.getPhysicalBonds()){
                    if(!other_bond.isBondOfType("internal_bond"))
                        continue;
                    Geometry other_paired_geometry = other_bond.getOppositeGeometry(other_geometry);
                    if(other_geometry.getId() < other_paired_geometry.getId())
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

        double[]    u = subtract(g1_b.getMassLocation(), g1_a.getMassLocation());
        double[]    v = subtract(g2_b.getMassLocation(), g2_a.getMassLocation());
        double[]    w = subtract(g1_a.getMassLocation(), g2_a.getMassLocation());
        double      a = dot(u,u);         // always >= 0
        double      b = dot(u,v);
        double      c = dot(v,v);         // always >= 0
        double      d = dot(u,w);
        double      e = dot(v,w);
        double      D = (a*c) - (b*b);        // always >= 0
        double      sc, sN, sD = D;       // sc = sN / sD, default sD = D >= 0
        double      tc, tN, tD = D;       // tc = tN / tD, default tD = D >= 0

        double SMALL_NUM = 0.000001;

        // compute the line parameter_map of the two closest points
        if (D < SMALL_NUM) { // the lines are almost parallel
            sN = 0.0;         // force using point P0 on segment S1
            sD = 1.0;         // to prevent possible division by 0.0 later
            tN = e;
            tD = c;
        }
        else {                 // get the closest points on the infinite lines
            sN = ((b*e) - (c*d));
            tN = ((a*e) - (b*d));
            if (sN < 0.0) {        // sc < 0 => the s=0 edge is visible
                sN = 0.0;
                tN = e;
                tD = c;
            }
            else if (sN > sD) {  // sc > 1  => the s=1 edge is visible
                sN = sD;
                tN = e + b;
                tD = c;
            }
        }

        if (tN < 0.0) {            // tc < 0 => the t=0 edge is visible
            tN = 0.0;
            // recompute sc for this edge
            if (-d < 0.0)
                sN = 0.0;
            else if (-d > a)
                sN = sD;
            else {
                sN = -d;
                sD = a;
            }
        }
        else if (tN > tD) {      // tc > 1  => the t=1 edge is visible
            tN = tD;
            // recompute sc for this edge
            if ((-d + b) < 0.0)
                sN = 0;
            else if ((-d + b) > a)
                sN = sD;
            else {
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

        double[] p1 = add(g2_a.getMassLocation(), c1);
        double[] p2 = add(g2_a.getMassLocation(), c2);

        double p_1 = norm(subtract(p1, g1_a.getMassLocation())) / norm(u);
        double p_2 = norm(subtract(p2, g2_a.getMassLocation())) / norm(v);
        double distance = norm(line);


        double[] force = Maths.generateEmpty3DVector();
        if(distance < r1 + r2){
            double overlap = Math.abs(distance - (r1 + r2));
            double[] normalized_line = normalize(line);

            double E = 100;
            double force_overlap = E * Math.pow(r1, 1/2) * Math.pow(overlap, 3/2);


            double[] f1_a = Matrix.scalarMult(-(1 - p_1) * force_overlap, normalized_line);
            double[] f1_b = Matrix.scalarMult(-p_1 * force_overlap, normalized_line);
            double[] f2_a = Matrix.scalarMult((1 - p_2) * force_overlap, normalized_line);
            double[] f2_b = Matrix.scalarMult(p_2 * force_overlap, normalized_line);

            g1_b.applyForce(f1_b, true);
            g2_a.applyForce(f2_a, true);
            g2_b.applyForce(f2_b, true);
            g1_a.addPressure(Matrix.norm(f1_a));

            force = f1_a;
        }
        return force;
    }



    @Override
    public void parseJSONParameters(JSONObject force_data) {

    }

    @Override
    public void deserialize(DataInputStream is) throws IOException {

    }

    @Override
    public void serialize(DataOutputStream os) throws IOException {

    }
}
