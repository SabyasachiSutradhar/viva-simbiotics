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

package simbiotics.library.structures;

/**
 * Created by jonny on 26/02/17.
 */
public class Position {
    public double x;
    public double y;
    public double z;

    public Position(){}
    public Position(double[] array){
        setX(array[0]);
        setY(array[1]);
        setZ(array[2]);
    }
    public Position(Double[] array){
        setX(array[0]);
        setY(array[1]);
        setZ(array[2]);
    }
    public Position(double x, double y, double z){
        setX(x);
        setY(y);
        setZ(z);
    }
    public Position getCopy(){
        return new Position(x, y, z);
    }

    public int hashCode(){
        double val = (11 * getX()) + (19 * getY()) + (27 * getZ());
        return (int)val;
    }

    public boolean equals(Object object){
        if(object instanceof Position){
            Position position2 = (Position)object;
            return getX() == position2.getX() && getY() == position2.getY() && getZ() == position2.getZ();
        }
        return false;
    }

    public double getX(){
        return x;
    }

    public void setX(double x){
        this.x = x;
    }

    public double getY(){
        return y;
    }

    public void setY(double y){
        this.y = y;
    }

    public double getZ(){
        return z;
    }

    public void setZ(double z){
        this.z = z;
    }

    public double[] array(){
        return new double[]{x, y, z};
    }

    public String toString(){
        return "["+x+", "+y+", "+z+"]";
    }
}
