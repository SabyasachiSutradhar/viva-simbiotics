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

package simbiotics.library.devices.optical_density;

import simbiotics.plugs.base.Device;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.model.World;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;

/**
 * Created by jonny on 12/07/15.
 */
public class Spectrophotometer extends Device {
    public double x_resolution = 0.2;
    public double y_resolution = 0.2;

    /** Constructor(s) **/
    public Spectrophotometer(){
        this(0.2, 0.2);
    }
    public Spectrophotometer(double x_resolution, double y_resolution){
        super("spectrophotometer");
        this.x_resolution = x_resolution;
        this.y_resolution = y_resolution;
    }
    public Spectrophotometer getCopy(){
        return new Spectrophotometer(x_resolution, y_resolution);
    }

    /** Run the Optical Density scan **/
    public double automate(){

        // initialise the results collection variables
        double detected, result, average, total = 0;

        // initialise the X, Y and cell_radius variables to describe geometry locations
        double x, y, r;

        // initialise the results array
        ArrayList<Double> results = new ArrayList<Double>();

        // get the size of the world, and calculate the number of points on the X and Y axis
        final double x_max = World.getInstance().getMaxBounds()[0];
        final double y_max = World.getInstance().getMaxBounds()[1];
        final int x_num_of_points = (int)(((2*x_max + x_resolution)) / x_resolution);
        final int y_num_of_points = (int)(((2*y_max + y_resolution)) / y_resolution);

        // initialise the light ray status array
        boolean[][] light_rays = new boolean[y_num_of_points][x_num_of_points];
        for(boolean[] y_row: light_rays)
            Arrays.fill(y_row, Boolean.TRUE);

        // loop through all of the geometries
        for(Geometry geometry: World.getInstance().getGeometryList()) {

            // get the X and Y povray, and the cell_radius of the geometry
            x = geometry.getMassLocation()[0];
            y = geometry.getMassLocation()[1];
            r = geometry.getDiameter() / 2;

            // normalise the X and Y coordinates (to map to the position indices)
            x += x_max;
            y += y_max;

            // get the start and end indexes of the collection of light rays which surround the geometry
            int y_start  = (int)Math.floor((y - r) / y_resolution),
                y_end    = (int)Math.floor(((y + r + y_resolution) / y_resolution)),
                x_start  = (int)Math.floor(((x - r) / x_resolution)),
                x_end    = (int)Math.floor(((x + r + x_resolution) / x_resolution));

            // bound y and x start/end indices
            y_start = y_start < 0 ? 0 : y_start;
            y_end = y_end >= light_rays.length ? light_rays.length-1 : y_end;
            x_start = x_start < 0 ? 0 : x_start;
            x_end = x_end >= light_rays[0].length ? light_rays[0].length-1 : x_end;

            // loop through the points surrounding the geometry and check if the geometry blocks those light rays
            for(int i = y_start; i < y_end; i++)
                for(int j = x_start; j < x_end; j++)
                    if(Math.pow((j * x_resolution) - x, 2) + Math.pow((i * y_resolution) - y, 2) < Math.pow(r, 2))
                        light_rays[i][j] = false;
        }

        // collate all of the results
        for(int i = 0; i < light_rays.length; i++){

            // for this Y plane, collate how many light rays were detected
            detected = 0;
            for(int j = 0; j < light_rays[i].length; j++) if(light_rays[i][j]) detected++;

            // for this Y plane, calculate the percentage of light rays which were absorbed, and add it to the list of results
            result = detected / light_rays[i].length;
            results.add(result);
        }

        // calculate the average OD and return that average
        for(double resultValue: results) total += resultValue;
        average = total / results.size();

        // return the calculate OD measurement - log(1/avg)
        return Math.log(1 / average);
    }

    /** Getters and setters for the resolution of the Optical Density scan **/
    public void setXYResolution(double xResolution, double yResolution){
        setXResolution(xResolution);
        setYResolution(yResolution);
    }
    public void setYResolution(double yResolution){
        this.y_resolution = yResolution;
    }
    public void setXResolution(double xResolution){
        this.x_resolution = xResolution;
    }
    public double getYResolution(){
        return this.y_resolution;
    }
    public double getXResolution(){
        return this.x_resolution;
    }



    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException{
        super.deserialize(is);
        x_resolution = is.readDouble();
        y_resolution = is.readDouble();
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException {
        super.serialize(os);
        os.writeDouble(x_resolution);
        os.writeDouble(y_resolution);
    }
}
