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

package simbiotics.library.devices.flow;

import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.base.Device;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;

/**
 * Created by jonny on 12/07/15.
 */
public class FluidShearing extends Device {

    public double a_resolution = 5;
    public double b_resolution = 5;
    public Axis axis;
    public Axis a_axis;
    public Axis b_axis;
    public double flow_direction;
    public double flow_force;

    /** Constructor(s) **/
    public FluidShearing(){
        this(Axis.X, 0.2, 0.2, 5, 1);
    }

    public FluidShearing(Axis axis, double a_resolution, double b_resolution, double flow_force, double flow_direction){
        super("fluid_shearing");
        this.axis = axis;
        this.a_resolution = a_resolution;
        this.b_resolution = b_resolution;
        this.flow_force = flow_force;
        this.flow_direction = flow_direction;
        switch(axis){
            case X:
                a_axis = Axis.Y;
                b_axis = Axis.Z;
                break;
            case Y:
                a_axis = Axis.X;
                b_axis = Axis.Z;
                break;
            case Z:
                a_axis = Axis.X;
                b_axis = Axis.Y;
                break;
        }
    }
    public FluidShearing getCopy(){
        return new FluidShearing(axis, a_resolution, b_resolution, flow_force, flow_direction);
    }

    public void run(){
        automate();
    }

    /** Run the Optical Density scan **/
    public void automate(){

        // initialise the X, Y and cell_radius variables to describe geometry locations
        double y, z, r;

        // get the size of the world, and calculate the number of points on the X and Y axis
        double y_max = World.getInstance().getMaxBounds()[1];
        double z_max = World.getInstance().getMaxBounds()[2];
        int y_num_of_points = (int)(((2*y_max + a_resolution)) / a_resolution);
        int z_num_of_points = (int)(((2*z_max + b_resolution)) / b_resolution);

        // initialise the light ray status array
        Geometry[][] flow_channels = new Geometry[z_num_of_points][y_num_of_points];
        for(Geometry[] z_row: flow_channels)
            Arrays.fill(z_row, null);

        // loop through all of the geometries
        for(Geometry geometry: World.getInstance().getGeometryList()){

            // get the X and Y position, and the cell_radius of the geometry
            y = geometry.getMassLocation()[1];
            z = geometry.getMassLocation()[2];
            r = geometry.getDiameter() / 2;

            // normalise the X and Y coordinates (to map to the position indices)
            y += y_max;
            z += z_max;

            // get the start and end indexes of the collection of light rays which surround the geometry
            int z_index  = (int)Math.floor(z / b_resolution),
                y_index  = (int)Math.floor(y / a_resolution);

            // bound z and x start/end indices
            z_index = z_index < 0 ? 0 : z_index;
            z_index = z_index >= flow_channels.length ? flow_channels.length-1 : z_index;
            y_index = y_index < 0 ? 0 : y_index;
            y_index = y_index >= flow_channels[0].length ? flow_channels[0].length-1 : y_index;

            // loop through the points surrounding the geometry and check if the geometry blocks those light rays
            if(Math.pow((y_index * a_resolution) - y, 2) + Math.pow((z_index * b_resolution) - z, 2) < Math.pow(r, 2)){
                if(flow_channels[z_index][y_index] != null)
                    if(geometry.getMassLocation()[axis.ordinal()] * flow_direction > flow_channels[z_index][y_index].getMassLocation()[axis.ordinal()] * flow_direction)
                        continue;
                flow_channels[z_index][y_index] = geometry;
            }
        }

        for(int i = 0; i < flow_channels.length; i++){
            for(int j = 0; j < flow_channels[i].length; j++){
                Geometry geometry = flow_channels[i][j];
                if(geometry == null)
                    continue;

                // force scaling
                double height = geometry.getMassLocation()[1] + y_max;
                double scaling = height / (2 * y_max);
                double[] force = new double[3];

                force[axis.ordinal()] = flow_force * flow_direction * scaling;

                geometry.applyForce(force);
            }
        }
    }

    /** Getters and setters for the resolution of the Optical Density scan **/
    public void setXYResolution(double xResolution, double yResolution){
        setXResolution(xResolution);
        setYResolution(yResolution);
    }
    public void setYResolution(double yResolution){
        this.b_resolution = yResolution;
    }
    public void setXResolution(double xResolution){
        this.a_resolution = xResolution;
    }
    public double getYResolution(){
        return this.b_resolution;
    }
    public double getXResolution(){
        return this.a_resolution;
    }



    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException{
        super.deserialize(is);
        a_resolution = is.readDouble();
        b_resolution = is.readDouble();
        axis = Axis.valueOf(is.readUTF());
        flow_direction = is.readDouble();
        flow_force = is.readDouble();
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException {
        super.serialize(os);
        os.writeDouble(a_resolution);
        os.writeDouble(b_resolution);
        os.writeUTF(axis.name());
        os.writeDouble(flow_direction);
        os.writeDouble(flow_force);
    }
}
