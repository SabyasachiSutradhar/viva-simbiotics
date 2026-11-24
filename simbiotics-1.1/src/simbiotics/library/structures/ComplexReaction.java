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

import simbiotics.plugs.interfaces.iReaction;
import simbiotics.utils.resolvers.MechanismResolver;
import simbiotics.plugs.interfaces.iHaveMechanism;

import java.util.*;

/**
 * Created by jonny on 07/02/17.
 */
public class ComplexReaction implements iHaveMechanism, iReaction {

    public String id = "";
    public boolean active = true;
    public double rate = 0.1;

    protected HashMap<String, Double> reactant_map = new HashMap<>();
    protected HashMap<String, Double> product_map = new HashMap<>();

    public String reactants = "";
    public String products = "";

    public ComplexReaction(){
        MechanismResolver.add(this);
    }
    public ComplexReaction(String id){
        this();
        this.id = id;
    }
    public ComplexReaction(String id, double rate){
        this();
        this.id = id;
        this.rate = rate;
    }
    public ComplexReaction getCopy(){
        ComplexReaction complex_reaction = new ComplexReaction(id, rate);
        complex_reaction.active = active;
        complex_reaction.reactants = reactants;
        complex_reaction.products = products;

        if(hasReactants())
            for(Map.Entry<String, Double> reactant : reactant_map.entrySet())
                complex_reaction.addReactant(reactant.getKey(), reactant.getValue());

        if(hasProducts())
            for(Map.Entry<String, Double> product : product_map.entrySet())
                complex_reaction.addProduct(product.getKey(), product.getValue());

        return complex_reaction;
    }

    public void resolveMechanism(){
        resolveReactants();
        resolveProducts();

        if(reactants.equals("")){
            if(hasReactants()){
                for(Map.Entry<String, Double> reactant : reactant_map.entrySet()){
                    String text = reactant.getKey();
                    double n = reactant.getValue();
                    if(n > 1)
                        text = n+"("+text+")";
                    reactants = reactants + text + " + ";
                }
                reactants = reactants.substring(0, reactants.length() - 3);
            }
        }

        if(products.equals("")){
            if(hasProducts()){
                for(Map.Entry<String, Double> product : product_map.entrySet()){
                    String text = product.getKey();
                    double n = product.getValue();
                    if(n > 1)
                        text = n+"("+text+")";
                    products = products + text + " + ";
                }
                products = products.substring(0, products.length() - 3);
            }
        }
    }

    public void resolveReactants(){
        if(reactants.equals(""))
            return;

        String[] tokens = reactants.split("\\+");

        for(String reactant : tokens){
            double n = 1;
            String reactant_id = reactant;
            if(reactant.contains("(")){
                String[] subtokens = reactant.split("\\(");

                n = Double.parseDouble(subtokens[0]);
                reactant_id = subtokens[1];
                reactant_id = reactant_id.replace(")", "");
            }
            reactant_id = reactant_id.replace(" ", "");
            addReactant(reactant_id, n);
        }
    }

    public void resolveProducts(){
        if(products.equals(""))
            return;
        String[] tokens = products.split("\\+");

        for(String product : tokens){
            double n = 1;
            String product_id = product;
            if(product.contains("(")){
                String[] subtokens = product.split("\\(");

                n = Double.parseDouble(subtokens[0]);
                product_id = subtokens[1];
                product_id = product_id.replace(")", "");


            }
            product_id = product_id.replace(" ", "");
            addProduct(product_id, n);
        }
    }

    public boolean run(HashMap<String, Double> species){
        if(hasReactants())
            for(Map.Entry<String, Double> reactant : reactant_map.entrySet()){
                if(species.get(reactant.getKey()) < reactant.getValue()){
                    System.out.println("YOOOO");

                    return false;
                }
                species.put(reactant.getKey(), species.get(reactant.getKey()) - reactant.getValue());
            }
        if(hasProducts())
            for(Map.Entry<String, Double> product : product_map.entrySet())
                species.put(product.getKey(), species.get(product.getKey()) + product.getValue());

        return true;
    }



    ///////////////////////////////////////////////////////////////
    /////////       Reactions                       ///////////////
    ///////////////////////////////////////////////////////////////

    public void addReactant(String reactant, double number){
        if(reactant_map == null)
            reactant_map = new HashMap<>();
        if(reactant_map.containsKey(reactant))
            reactant_map.put(reactant, reactant_map.get(reactant) + number);
        reactant_map.put(reactant, number);
    }

    public void removeReactant(String reactant, double number){
        if(reactant_map == null)
            return;
        if(!reactant_map.containsKey(reactant))
            return;
        reactant_map.put(reactant, reactant_map.get(reactant) + number);
    }

    public boolean hasReactants(){
        if(reactant_map == null)
            return false;
        return reactant_map.size() > 0;
    }

    public Set<String> getReactantList(){
        if(reactant_map == null)
            return null;
        return reactant_map.keySet();
    }

    public HashMap<String, Double> getReactantMap(){
        return reactant_map;
    }



    ///////////////////////////////////////////////////////////////
    /////////       Products                        ///////////////
    ///////////////////////////////////////////////////////////////

    public void addProduct(String product, double number){
        if(product_map == null)
            product_map = new HashMap<>();
        if(product_map.containsKey(product))
            product_map.put(product, product_map.get(product) + number);
        product_map.put(product, number);
    }

    public void removeProduct(String product, double number){
        if(product_map == null)
            return;
        if(!product_map.containsKey(product))
            return;
        product_map.put(product, product_map.get(product) + number);
    }
    public boolean hasProducts(){
        if(product_map == null)
            return false;
        return product_map.size() > 0;
    }

    public ArrayList<String> getProductList(){
        if(product_map == null)
            return null;
        return new ArrayList<>(product_map.keySet());
    }
    public HashMap<String, Double> getProductMap(){
        return product_map;
    }
    public double getRate(){
        return rate;
    }

    @Override
    public boolean isActive(){
        return active;
    }

    @Override
    public void setActive(boolean active){
        this.active = active;
    }

    @Override
    public String getId(){
        return id;
    }


}
