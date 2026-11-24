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

import cx3dp.physics.diffusion.AbstractDiffusionNode;
import cx3dp.spacialOrganisation.AbstractPartitionManager;
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import simbiotics.library.chemistry.Chemical;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;

/**
 * Created by jonny on 04/12/16.
 */
public class MembraneFlux {
    public String chemical_id = "";
    public double permeation_coefficient = 0;
    public boolean osmotic = false;
    public boolean poisson = true;
    public boolean interpolated = false;

    private double amount = 0;
    private Chemical intracellular;
    private Chemical extracellular;

    public MembraneFlux(){
    }

    public MembraneFlux(String chemical_id, double permeation_coefficient, boolean osmotic){
        this(chemical_id, permeation_coefficient, osmotic, true);
    }
    public MembraneFlux(String chemical_id, double permeation_coefficient, boolean osmotic, boolean poisson){
        this.chemical_id = chemical_id;
        this.permeation_coefficient = permeation_coefficient;
        this.osmotic = osmotic;
        this.poisson = poisson;
    }
    public MembraneFlux(String chemical_id, double permeation_coefficient, boolean osmotic, boolean poisson, boolean interpolated){
        this.chemical_id = chemical_id;
        this.permeation_coefficient = permeation_coefficient;
        this.osmotic = osmotic;
        this.poisson = poisson;
        this.interpolated = interpolated;
    }
    public MembraneFlux getCopy(){
        MembraneFlux membrane_flux = new MembraneFlux(chemical_id, permeation_coefficient, osmotic, poisson, interpolated);
        return membrane_flux;
    }

    public void run(iAgent cell, double time_step){
        if(osmotic)
            passiveMechanism(cell, time_step);
        else
            activeMechanism(cell, time_step);
    }

    public void apply(){
    }

    public void passiveMechanism(iAgent cell, double time_step){
        Geometry geometry = cell.getGeometry();

        extracellular = geometry.getExtracellularChemicals().get(chemical_id);
        intracellular = geometry.getIntracellularChemicals().get(chemical_id);

        double extracellular_conc = interpolated ?
                World.getInstance().getExtracellularSheppardConcentration(chemical_id, geometry.getMassLocation()) :
                World.getInstance().getExtracellularConcentration(chemical_id, geometry.getMassLocation());

        double intracellular_conc = intracellular.getConcentration(cell.getGeometry());
        double conc_dif = extracellular_conc - intracellular_conc;

        if(conc_dif == 0)
            return;

        double D = permeation_coefficient * time_step;

        // J is the diffusion flux in dimensions of [(amount of substance) length^2 time^-1] we consider D in (micrometer^2/hour)
        double J = D * conc_dif;// / geometry.getRadius();  // COULD HAVE DISTANCE BEING THE RADIUS [double J = D * diff_conc / geometry.getRadius()]

        // calculate the amount based on the flux, cross section and time step
        amount = J * cell.getBody().getSurfaceArea() * time_step;

        if(poisson){
            int sign = amount >= 0 ? 1 : -1;
            amount = getPoisson(Math.abs(amount));
            amount *= sign;
        }

        if(amount > 0 && extracellular.getFutureQuantity() < amount)
            amount = poisson ? Math.floor(extracellular.getFutureQuantity()) : extracellular.getFutureQuantity();

        if(amount < 0 && intracellular.getFutureQuantity() < -amount)
            amount = poisson ? -Math.floor(intracellular.getFutureQuantity()) : -intracellular.getFutureQuantity();


        intracellular.addQuantity(amount);
        extracellular.addQuantity(-amount);
    }

    public int getPoisson(double lambda){
        double L = Math.exp(-lambda);
        double p = 1.0;
        int k = 0;

        do{
            k++;
            p *= Math.random();
        }while(p > L);

        return k - 1;
    }

    public void activeMechanism(iAgent cell, double time_step){
        Geometry geometry = cell.getGeometry();
        amount = permeation_coefficient * time_step;

        extracellular = geometry.getExtracellularChemicals().get(chemical_id);
        intracellular = geometry.getIntracellularChemicals().get(chemical_id);

        double extracellular_quantity = interpolated ? getInterpolatedQuantity(chemical_id, geometry) : extracellular.getFutureQuantity();

        if(poisson){
            int sign = amount >= 0 ? 1 : -1;
            amount = getPoisson(Math.abs(amount));
            amount *= sign;
        }

        if(amount > 0)
            if(extracellular_quantity < amount)
                amount = poisson ? Math.floor(extracellular_quantity) : extracellular_quantity;

        if(amount < 0)
            if(intracellular.getFutureQuantity() < -amount)
                amount = -intracellular.getFutureQuantity();

        intracellular.addQuantity(amount);
        extracellular.addQuantity(-amount);

    }

    public double getInterpolatedQuantity(String substance_id, Geometry geometry){
        double extra_conc = World.getInstance().getExtracellularSheppardConcentration(substance_id, geometry.getMassLocation());
        AbstractPartitionManager p = PartitionManagerResolver.I().getByCoordinate(geometry.getMassLocation());
        AbstractDiffusionNode node = p.getDiffusionNode().getDiffusionNodeByPosition(geometry.getMassLocation());
        return extra_conc * node.getVolume();
    }

    public String getSpeciesId(){
        return chemical_id;
    }

    public void setSpeciesId(String substance_id){
        this.chemical_id = substance_id;
    }

    public double setPermeationCoefficient(){
        return permeation_coefficient;
    }

    public void setPermeationCoefficient(double rate){
        this.permeation_coefficient = rate;
    }

}
