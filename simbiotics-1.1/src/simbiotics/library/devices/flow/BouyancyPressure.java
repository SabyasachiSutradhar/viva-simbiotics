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

/**
 * Created by jonny on 12/07/15.
 */
public class BouyancyPressure extends Device {

    public Axis axis;
    public Axis a_axis;
    public Axis b_axis;
    public double flow_direction;
    public double flow_force;

    /** Constructor(s) **/
    public BouyancyPressure(){
        this(Axis.Y, 5, 1);
    }

    public BouyancyPressure(Axis axis, double flow_force, double flow_direction){
        super("fluid_shearing");
        this.axis = axis;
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
    public BouyancyPressure getCopy(){
        return new BouyancyPressure(axis, flow_force, flow_direction);
    }

    public void run(){
        automate();
    }

    /** Run the Optical Density scan **/
    public void automate(){

        for(Geometry geometry : World.getInstance().getGeometryList()){

            double y_max = World.getInstance().getMaxBounds()[axis.ordinal()];

            // force scaling
            double height = geometry.getMassLocation()[1] + y_max;
            double scaling = height / (2 * y_max);
            double[] force = new double[3];

            force[axis.ordinal()] = scaling * flow_force * flow_direction;

            geometry.applyForce(force);
        }
    }


    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException{
        super.deserialize(is);
        axis = Axis.valueOf(is.readUTF());
        flow_direction = is.readDouble();
        flow_force = is.readDouble();
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException {
        super.serialize(os);
        os.writeUTF(axis.name());
        os.writeDouble(flow_direction);
        os.writeDouble(flow_force);
    }
}
