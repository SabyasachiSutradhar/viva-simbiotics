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

package simbiotics.library.boundaries;

import simbiotics.core.boundaries.BoundaryCondition;
import simbiotics.plugs.base.Geometry;
import simbiotics.utils.json.JSONObject;
import simbiotics.utils.orientation.AxisFace;

/**
 * Created by jonny on 21/02/16.
 */
public class CyclicalCountingBoundary extends BoundaryCondition {

    public int escapees;

    /** Constructors and copy **/
    public CyclicalCountingBoundary(){
        super();
    }
    public CyclicalCountingBoundary(double position){
        super(position);
    }
    public CyclicalCountingBoundary(double position, AxisFace axis_face){
        super(position, axis_face);
    }
    public BoundaryCondition getCopy(){
        return new CyclicalCountingBoundary(position, axis_face);
    }

    /** Boundary position law **/
    @Override
    public double calculatePositionFromBoundary(Geometry geometry, int axis){
        double cell_position = geometry.getTemporaryMassLocation()[axis];

        if(axis_face.equals(AxisFace.MAX)){
            if(position < cell_position){
                geometry.wrapped(axis, 1);
                escapees++;
                return (-position + (cell_position - position) + 0.01);
            }
        }

        else{
            if(position > cell_position){
                geometry.wrapped(axis, -1);
                escapees++;
                return (-position - (position - cell_position) - 0.01);
            }
        }

        return cell_position;
    }

    public String getID(){
        return "cyclical_counting";
    }

    /** Wrap a position (find its bounded world position given an absolute position) **/
    public double wrap(double cell_position){
        cell_position -= Math.signum(cell_position) * (position * 2);
        return cell_position;
    }

    /** Parse simbiotics.utils.json data (importing/loading) **/
    public void parseJSONParameters(JSONObject module_data){
        super.parseJSONParameters(module_data);
    }

    public String toString(){
        return escapees+"";
    }
}

