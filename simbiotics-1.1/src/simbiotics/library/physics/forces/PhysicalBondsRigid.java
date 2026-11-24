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

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Created by jonny on 12/07/15.
 */
public class PhysicalBondsRigid extends PhysicalForce {

    /** Constructors **/
    public PhysicalBondsRigid(){
        super("physical_bonds");
    }
    public PhysicalBondsRigid(String id){
        super(id);
    }

    /** Get the force of gravity **/
    public double[] getForce(Geometry geometry){
        double[] force_from_bonds = {0, 0, 0};

        PhysicalBond bond_j = null;
        PhysicalBond bond_k = null;

        /* for each bond */
        synchronized(geometry.physical_bonds){
            for(int i = 0; i < geometry.physical_bonds.size(); i++){
                PhysicalBond bond = geometry.physical_bonds.get(i);
                if(bond == null)
                    continue;
                if(bond.getBondType().equals("internal_bond")){
                    if(bond_j == null){
                        bond_j = bond;
                    }else if(bond_k == null){
                        bond_k = bond;

                        // make sure this is only run once per bond
                        double time = World.getInstance().getWorldTime();
                        if(bond.last_run == time)
                            continue;

                        // harold's calculations
                        Geometry geometry_j = bond_j.getOppositeGeometry(geometry);
                        Geometry geometry_k = bond_k.getOppositeGeometry(geometry);

                        double[] r_i = geometry.getMassLocation();
                        double[] r_j = geometry_j.getMassLocation();
                        double[] r_k = geometry_k.getMassLocation();

                        double[] r_ij = Matrix.subtract(r_j, r_i);
                        double[] r_ik = Matrix.subtract(r_k, r_i);

                        double angle = Matrix.dot(r_ij, r_ik);
                        double len_ij = Matrix.norm(r_ij);
                        double len_ik = Matrix.norm(r_ik);

                        double len_ij_sq = Math.pow(len_ij, 2);
                        double len_ik_sq = Math.pow(len_ik, 2);
                        double len_ij_cu = Math.pow(len_ij, 3);
                        double len_ik_cu = Math.pow(len_ik, 3);

                        double alpha = ((2 * len_ij_sq) * len_ik_sq - (angle * (len_ik_sq + len_ik_sq))) / (len_ij_cu * len_ik_cu);
                        double beta = (angle - len_ij_sq) / (len_ij_cu * len_ik);
                        double gamma = (angle - len_ik_sq) / (len_ij * len_ik_cu);

                        double k = 0.1;

                        double[] force = Matrix.scalarMult(-k, Matrix.add(Matrix.scalarMult(alpha, r_i), Matrix.add(Matrix.scalarMult(beta, r_j), Matrix.scalarMult(gamma, r_k))));

                        double[] force_i = force;
                        double[] force_j = Matrix.scalarMult(-0.5, force);
                        double[] force_k = Matrix.scalarMult(-0.5, force);

                        geometry.applyForce(force_i);
                        geometry_j.applyForce(force_j);
                        geometry_k.applyForce(force_k);
                    }
                }

                bond.run();
                force_from_bonds = Matrix.add(force_from_bonds, bond.getForceOn(geometry));
            }
        }
        return force_from_bonds;
    }
    /** Get a copy of this gravity component **/
    public PhysicalBondsRigid getCopy(){
        return new PhysicalBondsRigid();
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
