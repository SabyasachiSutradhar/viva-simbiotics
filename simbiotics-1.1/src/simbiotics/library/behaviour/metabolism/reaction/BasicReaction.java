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

package simbiotics.library.behaviour.metabolism.reaction;

import simbiotics.plugs.interfaces.iReaction;

/**
 * Created by jonny on 26/01/16.
 */
public class BasicReaction implements iReaction {
    public String reaction_id;
    public boolean active;

    public String[] reactants;
    public String[] products;

    public double forward_rate;
    public double backward_rate;

    /** Constructors and copy **/
    public BasicReaction(String reaction_id, int num_of_reactant_spcies, int num_of_product_species, double forward_rate, double backward_rate){
        this.reaction_id = reaction_id;
        this.reactants = new String[num_of_reactant_spcies];
        this.products = new String[num_of_product_species];
        this.forward_rate = forward_rate;
        this.backward_rate = backward_rate;
    }
    public BasicReaction getCopy(){
        BasicReaction new_reaction = new BasicReaction(reaction_id, reactants.length, products.length, forward_rate, backward_rate);
        new_reaction.setReactants(reactants);
        new_reaction.setProducts(products);
        return new_reaction;
    }

    /** Getters and setters **/
    public double getForwardRate(){
        return forward_rate;
    }
    public void setForwardRate(double forward_rate){
        this.forward_rate = forward_rate;
    }
    public double getBackwardRate(){
        return backward_rate;
    }
    public void setBackwardRate(double backward_rate){
        this.backward_rate = backward_rate;
    }
    public String getId(){
        return reaction_id;
    }
    public void setReactants(String[] reactants){
        this.reactants = reactants;
    }
    public void setProducts(String[] products){
        this.products = products;
    }
    public String[] getReactants(){
        return reactants;
    }
    public String[] getProducts(){
        return products;
    }
    public boolean isActive(){
        return active;
    }
    public void setActive(boolean active){
        this.active = active;
    }
}
