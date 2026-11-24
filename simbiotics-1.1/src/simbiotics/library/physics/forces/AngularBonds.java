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
import simbiotics.core.objects.PhysicalBond;
import simbiotics.core.objects.PhysicalForce;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.model.World;
import simbiotics.utils.maths.Maths;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Created by jonny on 12/07/15.
 */
public class AngularBonds extends PhysicalForce {

    public double k_ang = 1;

    /** Constructors **/
    public AngularBonds(){
        super("physical_bonds");
    }
    public AngularBonds(double k_ang){
        super("physical_bonds");
        this.k_ang = k_ang;
    }
    public AngularBonds(String id){
        super(id);
    }

    /** Get the force of gravity **/
    public double[] getForce(Geometry geometry_i1){
        double[] force_from_bonds = {0, 0, 0};

        PhysicalBond bond_i_i1 = null;
        PhysicalBond bond_i1_i2 = null;

        /* for each bond */
        synchronized(geometry_i1.physical_bonds){
            for(int i = 0; i < geometry_i1.physical_bonds.size(); i++){
                PhysicalBond bond = geometry_i1.physical_bonds.get(i);

                if(bond == null){
                    continue;
                }
                double[] f_i1 = {0.0, 0.0, 0.0};

                if(bond.getBondType().equals("internal_bond")){
                    if(bond_i_i1 == null){
                        bond_i_i1 = bond;
                    }else if(bond_i1_i2 == null){
                        bond_i1_i2 = bond;


                        Geometry geometry_i = bond_i_i1.getOppositeGeometry(geometry_i1);
                        Geometry geometry_i2 = bond_i1_i2.getOppositeGeometry(geometry_i1);

                        double[] r_i = geometry_i.getMassLocation();
                        double[] r_i1 = geometry_i1.getMassLocation();
                        double[] r_i2 = geometry_i2.getMassLocation();

                        double[] l_i = World.getInstance().getShortestVectorBetween(r_i1, r_i);
                        double[] l_i1 = World.getInstance().getShortestVectorBetween(r_i2, r_i1);

                        double angle = Maths.angleBetween(l_i, l_i1);

                        double torque = k_ang * angle;

                        if(torque == 0 || Double.isNaN(torque))
                            continue;

                        double[] m = Matrix.crossProduct(l_i, l_i1);
                        double[] tau_i = Matrix.normalize(m);
                        double[] tau_i2 = Maths.negativeMatrix(tau_i);

                        double[] f_i = Matrix.scalarMult(torque / Math.pow(Matrix.norm(l_i), 2), Matrix.crossProduct(l_i, tau_i));
                        double[] f_i2 = Matrix.scalarMult(-torque / Math.pow(Matrix.norm(l_i1), 2), Matrix.crossProduct(l_i1, tau_i2));
                        f_i1 = Matrix.scalarMult(-1, Matrix.add(f_i, f_i2));

                        /*double[] l_i_2 = Matrix.subtract(r_i1, r_i);

                        // if this is a collision through a boundary, invert the force
                        if(l_i[0] != l_i_2[0] || l_i[1] != l_i_2[1] || l_i[2] != l_i_2[2]){
                            f_i[0] *= -1;
                            f_i[1] *= -1;
                            f_i[2] *= -1;
                        }

                        double[] l_i1_2 = Matrix.subtract(r_i2, r_i1);

                        // if this is a collision through a boundary, invert the force
                        if(l_i1[0] != l_i1_2[0] || l_i1[1] != l_i1_2[1] || l_i1[2] != l_i1_2[2]){
                            f_i2[0] *= -1;
                            f_i2[1] *= -1;
                            f_i2[2] *= -1;
                        }*/

                        geometry_i.applyForce(f_i);
                        geometry_i2.applyForce(f_i2);

                        bond_i_i1 = null;
                        bond_i1_i2 = null;
                    }
                }

                force_from_bonds = Matrix.add(force_from_bonds, f_i1);
            }
        }
        return force_from_bonds;
    }
    /** Get a copy of this gravity component **/
    public AngularBonds getCopy(){
        return new AngularBonds(k_ang);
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
