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

package simbiotics.library.physics.systems.diffusion;

import simbiotics.library.chemistry.Chemical;
import simbiotics.core.solvers.DiffusionSolver;
import simbiotics.core.model.World;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;
import cx3dp.physics.diffusion.AbstractDiffusionNode;
import cx3dp.utilities.Matrix;
import cx3dp.utilities.Rectangle;

import java.util.ArrayList;

/**
 * Created by jonny on 09/07/15.
 */
public class EfficientDiffusionOld extends DiffusionSolver {

    public EfficientDiffusionOld(){
        super("efficient");
    }
    public EfficientDiffusionOld(int nodeDepth){
        super("efficient", nodeDepth);
    }
    public EfficientDiffusionOld(double max_grid_width, double max_cell_width){
        super("efficient", 1 + Maths.log2((int) (max_grid_width / max_cell_width)));
        World.getInstance().pause(3000);
    }

    @Override
    public DiffusionSolver installInto(AbstractDiffusionNode node) {
        return new EfficientDiffusionOld(node);
    }
    public EfficientDiffusionOld(AbstractDiffusionNode node){
        super("efficient", node);
    }
    public void solve(AbstractDiffusionNode node) {

        //if the resistance in this voxel is too high, no diffusion occurs
        if(node.resistance == Double.MAX_VALUE) return;
        node.degrade(World.getInstance().getWorldTime());

        //get the list of intracellular_substances
        ArrayList<String> keys = new ArrayList<>(World.getInstance().getChemicalMap().keySet());

        //calculate in/out flowing quantity from neighbours
        for (AbstractDiffusionNode n_other : node.getNeighbourNodes()){

            if(node.getNodeId() > n_other.getNodeId())
                continue;

            //if the resistance in the neighbour voxel is too high, return
            if(n_other.getResistance() == Double.MAX_VALUE)
                continue;

            //get the distance between the center of the two voxels
            double distance = Matrix.distance(n_other.address.getCenter(), node.address.getCenter());

            //get the interface rectangle between the two voxels
            Rectangle r_other = n_other.address.getCommonSide(node.address) ;
            Rectangle r_this = node.address.getCommonSide(n_other.address);

            //get the cross-section from the rectangle interfaces
            double cross_section = Math.min(
                    r_other.getCrossSectionSize(),
                    r_this.getCrossSectionSize()
            );

            //for each of the intracellular_substances
            for(String key: keys){

                //get the substance in the neighbour voxel (contains its concentration)
                Chemical s_other = n_other.getChemicals().get(key);

                //make sure that this substance exists in this voxel
                if(!node.getChemicals().containsKey(key))
                    node.chemicals.put(key,s_other.getCopy());

                //get the substance in this voxel
                Chemical s_this = node.getChemical(key);

                // J is the diffusion flux in dimensions of [(amount of substance) length-2 time-1] we consider D in (micrometer^2/hour)
                double this_C = s_this.getConcentration(node);
                double other_C = s_other.getConcentration(n_other);
                double diff_C = other_C - this_C;

                // get the diffusion constant
                double D = s_this.getDiffusionConstant();

                // calculate the flux
                double J = D * diff_C  / distance;

                // calculate the amount based on the flux, cross section and time step
                double amount = J * cross_section * Constants.get("TIME_STEP");

                if(amount > 0 && s_other.getQuantity() < amount)
                    amount = s_other.getQuantity();

                if(amount < 0 && s_this.getQuantity() < -amount)
                    amount = s_this.getQuantity();

                s_this.addQuantity(amount);
                s_other.addQuantity(-amount);

            }
        }
    }
}
