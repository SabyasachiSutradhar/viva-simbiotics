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

package simbiotics.utils.tools.model_encoding;

import cx3dp.utilities.Matrix;
import simbiotics.core.solvers.PhysicsSolver;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iEncoding;
import simbiotics.core.model.World;
import simbiotics.utils.maths.Maths;
import simbiotics.visualisation.graphics.render.ColourSchemeManager;
import simbiotics.library.morphologies.CapsularBody;

import java.awt.*;

/**
 Created by jonny on 04/05/16. */
public class CellEncoding extends Encoding {

    /** Constructors **/
    public CellEncoding(){}
    public CellEncoding(String cell_type, double[] position, float radius, Color colour){
        addData("cell_type".intern(), cell_type);
        addData("position".intern(), position);
        addData("radius".intern(), radius);
        addData("colour".intern(), colour);
    }

    public void decodeInto(iAgent cell){
        if(getData("diameter") != null){
            cell.getBody().setBirthDiameter((double) getData("diameter"));
            cell.getBody().setDiameter((double) getData("diameter"));
        }
        if(getData("radius") != null){
            cell.getBody().setBirthDiameter(2 * ((double) getData("radius")));
            cell.getBody().setDiameter(2 * ((double) getData("radius")));
        }


        if(getData("position_1") != null){
            double[] position_1 = getData("position_1");
            double[] position_2 = getData("position_2");

            PhysicsSolver physics_solver = World.getInstance().getPhysicsSolver();
            if(physics_solver.is2D()){
                position_1[physics_solver.getAxis().ordinal()] = physics_solver.getPlane();
                position_2[physics_solver.getAxis().ordinal()] = physics_solver.getPlane();
            }

            double length = Matrix.norm(Matrix.subtract(position_1, position_2));
            cell.getBody().getFullBody().get(0).setMassLocation(position_1);
            cell.getBody().getFullBody().get(1).setMassLocation(position_2);
            cell.getBody().getFullBody().get(0).updateSpatialOrganizationNodePosition();
            cell.getBody().getFullBody().get(1).updateSpatialOrganizationNodePosition();
            ((CapsularBody) cell.getBody()).setMassByTargetVolume(Maths.getVolumeOfCapsule(length, cell.getBody().getRadius()));
            ((CapsularBody) cell.getBody()).setLength(length);
        }

        if(getData("body_type") != null){
            iEncoding a;
            iEncoding b;
            double[] p1;
            double[] p2;
            double length;

            if(!getData("body_type").equals("singular")){
                a = getData("a");
                b = getData("b");
                p1 = a.getData("position");
                p2 = b.getData("position");

                PhysicsSolver physics_solver = World.getInstance().getPhysicsSolver();
                if(physics_solver.is2D()){
                    p1[physics_solver.getAxis().ordinal()] = physics_solver.getPlane();
                    p2[physics_solver.getAxis().ordinal()] = physics_solver.getPlane();
                }

                length = Matrix.norm(Matrix.subtract(p1, p2));
                cell.getBody().getFullBody().get(0).setMassLocation(p1);
                cell.getBody().getFullBody().get(1).setMassLocation(p2);
                cell.getBody().getFullBody().get(0).updateSpatialOrganizationNodePosition();
                cell.getBody().getFullBody().get(1).updateSpatialOrganizationNodePosition();
                ((CapsularBody) cell.getBody()).setMassByTargetVolume(Maths.getVolumeOfCapsule(length, cell.getBody().getRadius()));
                ((CapsularBody) cell.getBody()).setLength(length);
            }else{
                cell.getGeometry().setMassLocation((double[]) getData("position"));
                cell.getGeometry().updateSpatialOrganizationNodePosition();
            }
        }
        cell.setColor((Color)getData("colour"));
        if(cell.getGeometry().getColor() == null)
            cell.setColor(ColourSchemeManager.getRandomColour(100));
    }

    public void merge(iEncoding encoding){

    }
}
