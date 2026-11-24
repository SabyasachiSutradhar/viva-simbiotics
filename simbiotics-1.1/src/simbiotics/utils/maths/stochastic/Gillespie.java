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

package simbiotics.utils.maths.stochastic;

import simbiotics.library.structures.ComplexReaction;

import java.util.*;

/**
 * Created by jonny on 07/02/17.
 */
public class Gillespie {
    protected ArrayList<String> reactions_occured = new ArrayList<>();

    public void run(HashMap<String, Double> species, HashMap<String, ComplexReaction> reactions, double time, double end_time){
        double dt;
        reactions_occured.clear();

        for(double t = time; t <= end_time; t += dt){

            // generate two random numbers
            double r1 = Math.random();
            double r2 = Math.random();

            // for all reactions, find the probability of one occuring
            double[] probability = new double[reactions.size()];
            int n = 0;
            for(Map.Entry<String, ComplexReaction> reaction : reactions.entrySet()){
                probability[n] = reaction.getValue().getRate();
                if(reaction.getValue().hasReactants())
                    for(String reactant : reaction.getValue().getReactantList()){
                        boolean sufficient_reactant = species.get(reactant) >= reaction.getValue().getReactantMap().get(reactant);
                        probability[n] *= (sufficient_reactant ? species.get(reactant) : 0);
                    }
                n++;
            }
            double total_probablity = 0;
            for(int j = 0; j < probability.length; j++)
                total_probablity += probability[j];

            dt = (1 / total_probablity) * Math.log(1 / r1);

            if(t + dt <= end_time){
                double lower_bounds = 0;
                double upper_bounds = 0;

                // find which reaction occurs
                int m = 0;

                //Collections.shuffle(keys);
                for(Map.Entry<String, ComplexReaction> reaction : reactions.entrySet()){
                    lower_bounds = upper_bounds;
                    upper_bounds = 0;
                    for(int k = 0; k <= m; k++)
                        upper_bounds += probability[k];
                    upper_bounds /= total_probablity;
                    m++;

                    if(r2 >= lower_bounds && r2 < upper_bounds)
                        if(reaction.getValue().run(species))
                            reactions_occured.add(reaction.getKey());
                }
            }
        }
    }

    public ArrayList<String> getReactionsOccured(){
        return reactions_occured;
    }
}
