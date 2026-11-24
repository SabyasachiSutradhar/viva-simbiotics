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

import cx3dp.physics.diffusion.AbstractDiffusionNode;
import cx3dp.spacialOrganisation.AbstractPartitionManager;
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import simbiotics.library.chemistry.Chemical;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iTransportMechanism;
import simbiotics.core.model.World;
import simbiotics.library.structures.FluxDirection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 28/08/16.
 */
public class ActiveTransport implements iTransportMechanism {

    public String mechanism_id = "active";
    public String mechanism_type = "active";
    private ArrayList<String> chemicals;
    private HashMap<String, Double> rates;
    private FluxDirection flux_direction;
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

    @Override
    public ActiveTransport getCopy(){
        ActiveTransport transport = new ActiveTransport();
        transport.interpolated = interpolated;

        if(chemicals != null)
            for(String substance_id : chemicals)
                transport.addChemical(substance_id);

        if(rates != null)
            for(Map.Entry<String, Double> rate : rates.entrySet())
                transport.addRate(rate.getKey(), rate.getValue());

        return transport;
    }

    @Override
    public void run(iAgent cell, double time_step, boolean lock_to_integer){
        Geometry geometry = cell.getGeometry();

        if(chemicals == null)
            return;

        for(String substance_id : chemicals){
            double amount = rates.get(substance_id) * time_step;

            Chemical extracellular = geometry.getExtracellularChemicals().get(substance_id);
            Chemical intracellular = geometry.getIntracellularChemicals().get(substance_id);

            double extracellular_quantity = interpolated ? getInterpolatedQuantity(substance_id, geometry) : extracellular.getQuantity();

            if(amount > 0 && extracellular_quantity < amount)
                amount = extracellular_quantity;

            if(amount < 0 && intracellular.getQuantity() < -amount)
                amount = -intracellular.getQuantity();

            intracellular.addQuantity(amount);
            extracellular.addQuantity(-amount);
        }
    }

    public double getInterpolatedQuantity(String substance_id, Geometry geometry){
        double extra_conc = World.getInstance().getExtracellularSheppardConcentration(substance_id, geometry.getMassLocation());
        AbstractPartitionManager p = PartitionManagerResolver.I().getByCoordinate(geometry.getMassLocation());
        AbstractDiffusionNode node =  p.getDiffusionNode().getDiffusionNodeByPosition(geometry.getMassLocation());
        return extra_conc * node.getVolume();
    }

    public void addChemical(String substance_id, double rate){
        if(!World.getInstance().getChemicalMap().get(substance_id).isDiffusable())
            return;

        addChemical(substance_id);
        if(rates == null)
            rates = new HashMap<>();
        rates.put(substance_id, rate);
    }

    public void addChemical(String substance_id){
        if(!World.getInstance().getChemicalMap().get(substance_id).isDiffusable())
            return;

        if(chemicals == null)
            chemicals = new ArrayList<>();
        chemicals.add(substance_id);
    }

    public void addRate(String substance_id, double rate){
        if(rates == null)
            rates = new HashMap<>();
        rates.put(substance_id, rate);
    }

    public void setFluxDirection(FluxDirection flux_direction){
        this.flux_direction = flux_direction;
    }

    public ArrayList<String> getChemicals(){
        return chemicals;
    }
}