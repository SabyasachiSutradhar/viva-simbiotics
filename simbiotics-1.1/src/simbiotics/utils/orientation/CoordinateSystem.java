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

package simbiotics.utils.orientation;

import cx3dp.utilities.Matrix;
import cx3dp.utilities.serialisation.CustomSerializable;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.Serializable;


/**
 * Created by jonny on 17/04/16.
 */
public class CoordinateSystem implements Serializable, Cloneable, CustomSerializable {

    private static final long serialVersionUID = -789934642140851182L;
    /* First axis of the local coordinate system.*/
    private double[] x_axis = {1.0, 0.0, 0.0};
    /* Second axis of the local coordinate system.*/
    private double[] y_axis = {0.0, 1.0, 0.0};
    /* Third axis of the local coordinate system.*/
    private double[] z_axis = {0.0, 0.0, 1.0};


    public CoordinateSystem getCopy(){
        CoordinateSystem cord = new CoordinateSystem();
        cord.x_axis = x_axis.clone();
        cord.y_axis = y_axis.clone();
        cord.z_axis = z_axis.clone();
        return cord;
    }

    /**
     * Returns the position in the local coordinate system (xAxis, yXis, zAxis)
     * of a point expressed in global cartesian coordinates ([1,0,0],[0,1,0],[0,0,1]).
     *
     * @param positionInGlobalCoord
     * @return
     */
    public double[] transformCoordinatesGlobalToLocal(double[] positionInGlobalCoord){
        return new double[]{
                Matrix.dot(positionInGlobalCoord, getXAxis()),
                Matrix.dot(positionInGlobalCoord, getYAxis()),
                Matrix.dot(positionInGlobalCoord, getZAxis())
        };
    }

    /**
     * Returns the position in in global cartesian coordinates ([1,0,0],[0,1,0],[0,0,1])
     * of a point expressed in the local coordinate system (xAxis, yXis, zAxis).
     *
     * @param positionInLocalCoord
     * @return
     */
    public double[] transformCoordinatesLocalToGlobal(double[] positionInLocalCoord){
        return new double[]{
                positionInLocalCoord[0] * getXAxis()[0] + positionInLocalCoord[1] * getYAxis()[0] + positionInLocalCoord[2] * getZAxis()[0],
                positionInLocalCoord[0] * getXAxis()[1] + positionInLocalCoord[1] * getYAxis()[1] + positionInLocalCoord[2] * getZAxis()[1],
                positionInLocalCoord[0] * getXAxis()[2] + positionInLocalCoord[1] * getYAxis()[2] + positionInLocalCoord[2] * getZAxis()[2]
        };
    }


    public double[] getXAxis(){
        return x_axis.clone();
    }
    public double[] getYAxis(){
        return y_axis.clone();
    }
    public double[] getZAxis(){
        return z_axis.clone();
    }


    public void rotate(double rotation_angle, double[] rotation_force){
        this.x_axis = Matrix.rotAroundAxis(x_axis, rotation_angle, rotation_force);
        this.y_axis = Matrix.rotAroundAxis(y_axis, rotation_angle, rotation_force);
        this.z_axis = Matrix.rotAroundAxis(z_axis, rotation_angle, rotation_force);
    }

    public double[] transformToPolar(double[] vector_to_point){
        double[] localCartesian = transformCoordinatesGlobalToLocal(vector_to_point);
        return new double[]{
                Math.sqrt(localCartesian[0] * localCartesian[0] + localCartesian[1] * localCartesian[1] + localCartesian[2] * localCartesian[2]),
                Math.atan2(Math.sqrt(localCartesian[0] * localCartesian[0] + localCartesian[1] * localCartesian[1]), localCartesian[2]),
                Math.atan2(localCartesian[1], localCartesian[0])
        };
    }

    public void turnToDirection(double[] direction){
        x_axis = Matrix.normalize(direction);
        z_axis = Matrix.crossProduct(x_axis, y_axis);
        double normOfZ = Matrix.norm(z_axis);
        if(normOfZ < 1E-10){
            // If new xAxis and old yAxis are aligned, we cannot use this scheme;
            // we start by re-defining new perp vectors. Ok, we loose the previous info, but
            // this should almost never happen....
            z_axis = Matrix.perp3(x_axis);
        }else{
            z_axis = Matrix.scalarMult((1 / normOfZ), z_axis);
        }
        y_axis = Matrix.crossProduct(z_axis, x_axis);

    }

    @Override
    public void deserialize(DataInputStream is) throws IOException{
        this.x_axis[0] = is.readDouble();
        this.x_axis[1] = is.readDouble();
        this.x_axis[2] = is.readDouble();

        this.y_axis[0] = is.readDouble();
        this.y_axis[1] = is.readDouble();
        this.y_axis[2] = is.readDouble();

        this.z_axis[0] = is.readDouble();
        this.z_axis[1] = is.readDouble();
        this.z_axis[2] = is.readDouble();
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException{
        os.writeDouble(this.x_axis[0]);
        os.writeDouble(this.x_axis[1]);
        os.writeDouble(this.x_axis[2]);

        os.writeDouble(this.y_axis[0]);
        os.writeDouble(this.y_axis[1]);
        os.writeDouble(this.y_axis[2]);

        os.writeDouble(this.z_axis[0]);
        os.writeDouble(this.z_axis[1]);
        os.writeDouble(this.z_axis[2]);

    }
}