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

package simbiotics.library.behaviour.membrane;

import simbiotics.library.chemistry.Chemical;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iTransportMechanism;
import simbiotics.core.model.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 28/08/16.
 */
public class PassiveTransport implements iTransportMechanism {

    public String mechanism_id = "passive";
    public String mechanism_type = "passive";
    public ArrayList<String> substances;
    public HashMap<String, Double> rates;
    public boolean interpolated = false;

    public String getMechanismId(){
        return mechanism_id;
    }
    public String getMechanismType(){
        return mechanism_type;
    }
    public void setMechanismId(String mechanism_id){
        this.mechanism_id = mechanism_id;
    }


    public PassiveTransport(){}

    @Override
    public PassiveTransport getCopy(){
        PassiveTransport transport = new PassiveTransport();
        transport.interpolated = interpolated;

        if(substances != null)
            for(String substance_id : substances)
                transport.addChemical(substance_id);

        if(rates != null)
            for(Map.Entry<String, Double> rate : rates.entrySet())
                transport.addRate(rate.getKey(), rate.getValue());

        return transport;
    }

    @Override
    public void run(iAgent cell, double time_step, boolean lock_to_integer){
        Geometry geometry = cell.getGeometry();

        for(String substance_id : substances){
            Chemical extracellular = geometry.getExtracellularChemicals().get(substance_id);
            Chemical intracellular = geometry.getIntracellularChemicals().get(substance_id);

            double extracellular_conc = interpolated ?
                    World.getInstance().getExtracellularSheppardConcentration(substance_id, geometry.getMassLocation()) :
                    extracellular.getConcentration(cell.getGeometry());

            double intracellular_conc = intracellular.getConcentration(cell.getGeometry());
            double diff_conc = extracellular_conc - intracellular_conc;

            if(diff_conc == 0)
                continue;

            double D = rates == null ? extracellular.getDiffusionConstant() : rates.containsKey(substance_id) ? rates.get(substance_id) : extracellular.getDiffusionConstant();

            // J is the diffusion flux in dimensions of [(amount of substance) length^2 time^-1] we consider D in (micrometer^2/hour)
            double J = D * diff_conc;// / geometry.getRadius();  // COULD HAVE DISTANCE BEING THE RADIUS [double J = D * diff_conc / geometry.getRadius()]

            // calculate the amount based on the flux, cross section and time step
            double amount = J * geometry.getSurfaceArea() * time_step;

            // DO POISSON DISTRIBUTION HERE
            if(lock_to_integer)
                amount = Math.round(amount);

            if(amount > 0 && extracellular.getQuantity() < amount)
                amount = extracellular.getQuantity();

            if(amount < 0 && intracellular.getQuantity() < -amount)
                amount = -intracellular.getQuantity();

            intracellular.addQuantity(amount);
            extracellular.addQuantity(-amount);

        }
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

    public void addChemical(String substance_id, double rate){
        addChemical(substance_id);
        addRate(substance_id, rate);
    }

    public void addChemical(String substance_id){
        if(substances == null)
            substances = new ArrayList<>();
        substances.add(substance_id);
    }

    public void addRate(String substance_id, double rate){
        if(rates == null)
            rates = new HashMap<>();
        rates.put(substance_id, rate);
    }

    public ArrayList<String> getChemicals(){
        return substances;
    }
}