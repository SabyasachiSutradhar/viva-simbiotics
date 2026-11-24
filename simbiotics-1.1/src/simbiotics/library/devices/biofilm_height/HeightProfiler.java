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

package simbiotics.library.devices.biofilm_height;

import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.base.Device;
import simbiotics.core.model.World;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 12/07/15.
 */
public class HeightProfiler extends Device {

    private ArrayList<String> agent_constraints;
    private HashMap<String, iConstraint> state_constraints;

    public double x_resolution = 1;
    public double z_resolution = 1;

    /** Constructor(s) **/
    public HeightProfiler(){
        this(1, 1);
    }
    public HeightProfiler(double x_resolution, double z_resolution){
        super("height_profiler");
        this.x_resolution = x_resolution;
        this.z_resolution = z_resolution;
    }
    public HeightProfiler getCopy(){
        return new HeightProfiler(x_resolution, z_resolution);
    }

    /** Run the Optical Density scan **/
    public HeightData automate(){
        HeightData height_data = new HeightData();

        // initialise the results collection variables
        double total = 0;
        double max_height = 0;

        // initialise the X, Y and cell_radius variables to describe geometry locations
        double x, y, z, r;

        // get the size of the world, and calculate the number of points on the X and Y axis
        final double x_max = World.getInstance().getMaxBounds()[0];
        final double y_max = World.getInstance().getMaxBounds()[1];
        final double z_max = World.getInstance().getMaxBounds()[2];
        final int x_num_of_points = (int)(((2*x_max + x_resolution)) / x_resolution);
        final int z_num_of_points = (int)(((2*z_max + z_resolution)) / z_resolution);

        // initialise the light ray status array
        double[][] biofilm_map = new double[z_num_of_points][x_num_of_points];
        for(double[] z_row: biofilm_map)
            Arrays.fill(z_row, 0);

        // loop through all of the geometries
        for(Geometry geometry: World.getInstance().getGeometryList()){

            if(agent_constraints != null)
                for(String agent_constraint : agent_constraints)
                    if(!geometry.getAgent().getType().equals(agent_constraint))
                        continue;

            if(state_constraints != null)
                for(Map.Entry<String, iConstraint> state_constraint : state_constraints.entrySet())
                    if(geometry.getAgent().hasState(state_constraint.getKey()))
                        if(state_constraint.getValue().equate(geometry.getAgent().getState(state_constraint.getKey())))
                            continue;

            // get the X and Y positions, and the cell_radius of the geometry
            x = geometry.getMassLocation()[0];
            y = geometry.getMassLocation()[1];
            z = geometry.getMassLocation()[2];
            r = geometry.getDiameter() / 2;

            // normalise the X and Y coordinates (to map to the position indices)
            x += x_max;
            z += z_max;

            // get the start and end indexes of the collection of light rays which surround the geometry
            int z_start = (int)Math.floor((z - r) / z_resolution),
                z_end   = (int)Math.floor(((z + r + z_resolution) / z_resolution)),
                x_start = (int)Math.floor(((x - r) / x_resolution)),
                x_end   = (int)Math.floor(((x + r + x_resolution) / x_resolution));

            // bound z and x start/end indices
            z_start = z_start < 0 ? 0 : z_start;
            z_end   = z_end >= biofilm_map.length ? biofilm_map.length - 1 : z_end;
            x_start = x_start < 0 ? 0 : x_start;
            x_end   = x_end >= biofilm_map[0].length ? biofilm_map[0].length - 1 : x_end;

            // loop through the points surrounding the geometry and check if the geometry blocks those light rays
            for(int i = z_start; i < z_end; i++){
                for(int j = x_start; j < x_end; j++){
                    if(Math.pow((j * x_resolution) - x, 2) + Math.pow((i * z_resolution) - z, 2) < Math.pow(r, 2)){
                        double height = y + y_max;

                        // if the new detected height is higher than the currently detected height for this ray, overwrite it
                        if(height > biofilm_map[i][j])
                            biofilm_map[i][j] = height;

                        // store if it is the maximum height seen so far
                        if(height > max_height)
                            max_height = height;
                    }
                }
            }
        }

        // collate all of the results
        for(int i = 0; i < biofilm_map.length; i++)
            for(int j = 0; j < biofilm_map[i].length; j++)
                total += biofilm_map[i][j];

        height_data.average = total / (x_num_of_points * z_num_of_points);
        height_data.sd = calculateSD(height_data.average, deepCopy(biofilm_map));
        height_data.cv = calculateCV(height_data.average, height_data.sd);
        height_data.map = biofilm_map;
        height_data.max = max_height;
        return height_data;
    }

    /** Calculate the standard deviation from a given average and an array of individual readings **/
    public double calculateSD(double average, double[][] light_rays){
        double total = 0;

        // subtract the average from all of the measurements, and square the result
        for(int i = 0; i < light_rays.length; i++)
            for(int j = 0; j < light_rays[i].length; j++)
                light_rays[i][j] = Math.pow(light_rays[i][j] - average, 2);

        // find the average of the new adjusted measurements, and square root the result
        for(int i = 0; i < light_rays.length; i++)
            for(int j = 0; j < light_rays[i].length; j++)
                total += light_rays[i][j];

        return Math.sqrt(total / (light_rays.length * light_rays[0].length));
    }

    public double[][] deepCopy(double[][] original){
        if(original == null)
            return null;

        final double[][] result = new double[original.length][];
        for(int i = 0; i < original.length; i++)
            result[i] = Arrays.copyOf(original[i], original[i].length);

        return result;
    }

    /** Calculate the coefficient variance from a given average and standard deviation **/
    public double calculateCV(double average, double sd){
        return (100 * sd) / average;
    }

    /** Getters and setters for the resolution of the Optical Density scan **/
    public void setXYResolution(double xResolution, double yResolution){
        setXResolution(xResolution);
        setYResolution(yResolution);
    }
    public void setYResolution(double yResolution){
        this.z_resolution = yResolution;
    }
    public void setXResolution(double xResolution){
        this.x_resolution = xResolution;
    }
    public double getYResolution(){
        return this.z_resolution;
    }
    public double getXResolution(){
        return this.x_resolution;
    }

    /** Constraints **/
    public void addStateConstraint(String state_id, iConstraint constraint){
        if(state_constraints == null)
            state_constraints = new HashMap<>();
        state_constraints.put(state_id, constraint);
    }

    public void addAgentConstraint(String agent_id){
        if(agent_constraints == null)
            agent_constraints = new ArrayList<>();
        agent_constraints.add(agent_id);
    }

    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException{
        super.deserialize(is);
        x_resolution = is.readDouble();
        z_resolution = is.readDouble();
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException {
        super.serialize(os);
        os.writeDouble(x_resolution);
        os.writeDouble(z_resolution);
    }
}
