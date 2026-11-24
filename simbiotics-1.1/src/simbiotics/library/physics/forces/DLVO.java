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
import simbiotics.core.objects.PhysicalForce;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.core.model.World;
import simbiotics.utils.maths.Maths;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;

import static cx3dp.utilities.Matrix.norm;
import static cx3dp.utilities.Matrix.normalize;
import static cx3dp.utilities.Matrix.scalarMult;

/**
 * Created by jonny on 12/07/15.
 */
public class DLVO extends PhysicalForce {

    public double Ces = 1e-10; //e-22 (N m)
    public double CvdW = 1e-13; //e-31 (N m^2)
    public double k = 5e1; //e7 (m^-1)

    private ArrayList<Geometry> collision_partners;

    /** Constructors **/
    public DLVO(){
        super("collisions");
    }
    public DLVO(String id){
        super(id);
    }

    /** Get the force of gravity **/
    public double[] getForce(Geometry geometry){
        double[] totalForceFromNeighbours = {0.0, 0.0, 0.0};
        double[] force_from_neighbour = {0.0, 0.0, 0.0};

        // for each neighbour
        for(PhysicalNode neighbour: geometry.getNeighboringPhysicalNodes(5)){

            // check this neighbour is a physical object
            Geometry other_geometry = (Geometry)neighbour;
            if(geometry.getId() < other_geometry.getId())
                continue;

            if(!other_geometry.isGeometric())
                continue;

            double[] c1 = geometry.getMassLocation();
            double[] c2 = other_geometry.getMassLocation();
            double[] line = World.getInstance().getShortestVectorBetween(c2, c1);

            // get the distance between the two points (length of the line)

            double d = norm(line);

            if(d < 6/k)
                d = 6/k;

            double[] line_2 = Matrix.subtract(c2, c1);
            double[] dir = normalize(line_2);

            // if this is a collision through a boundary, invert the force
            if(line[0] != line_2[0] || line[1] != line_2[1] || line[2] != line_2[2]){
                dir[0] *= -1;
                dir[1] *= -1;
                dir[2] *= -1;
            }

            force_from_neighbour = scalarMult((Ces * k * Math.exp(-k * d)) - (CvdW * Math.pow(d, -2)), dir);

         //   System.out.println("ES: " + (Ces * k * Math.exp(-k * d)));
         //   System.out.println("vdW: " + (-CvdW * Math.pow(d, -2)));
            if(Matrix.norm(force_from_neighbour) == 0)
                continue;

         //   System.out.println(Matrix.norm(force_from_neighbour));

            // FORCE
            totalForceFromNeighbours = Matrix.add(totalForceFromNeighbours, force_from_neighbour);
            other_geometry.applyForce(Maths.negativeMatrix(force_from_neighbour), true);

            // PRESSURE

            double pressure = Matrix.norm(force_from_neighbour);
            geometry.addPressure(pressure);
            System.out.println(pressure);
        }

        // set the overall pressure acting on this geometry


        // return the overall collision forces acting on it
        return totalForceFromNeighbours;
    }

    /** Get a copy of this gravity component **/
    public DLVO getCopy(){
        return new DLVO();
    }

    @Override
    public void parseJSONParameters(JSONObject force_data) {

    }

    @Override
    public void deserialize(DataInputStream is) throws IOException{

    }

    @Override
    public void serialize(DataOutputStream os) throws IOException{

    }
}
