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

import simbiotics.plugs.base.Exporter;
import simbiotics.library.structures.ComplexReaction;

import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 07/02/17.
 */
public class GillespieTest {


    public HashMap<String, Double> species;
    public HashMap<String, ComplexReaction> reactions;

    public static void main(String[] args){
        GillespieTest gillespie = new GillespieTest();
        gillespie.initialise0();
        gillespie.run();

    }
    public void initialise(){
        addSpecies("E", 10);
        addSpecies("S", 583);
        addSpecies("ES", 5);
        addSpecies("P", 13);

        ComplexReaction association = new ComplexReaction("association", 1);
        association.addReactant("E", 1);
        association.addReactant("S", 1);
        association.addProduct("ES", 1);

        ComplexReaction dissociation = new ComplexReaction("dissociation", 1);
        dissociation.addReactant("ES", 1);
        dissociation.addProduct("E", 1);
        dissociation.addProduct("S", 1);

        ComplexReaction production = new ComplexReaction("production", 0.1);
        production.addReactant("ES", 1);
        production.addProduct("E", 1);
        production.addProduct("P", 1);

        addReaction(association);
        addReaction(dissociation);
        addReaction(production);
    }

    public void initialise0b(){
        addSpecies("E", 0);
        addSpecies("S", 0);
        addSpecies("ES", 0);

        ComplexReaction create_e = new ComplexReaction("create_e", 0.1);
        create_e.addProduct("E", 1);
        ComplexReaction create_s = new ComplexReaction("create_s", 0.08);
        create_s.addProduct("S", 1);
        ComplexReaction degrade_s = new ComplexReaction("degrade_s", 0.001);
        degrade_s.addReactant("S", 1);
        ComplexReaction degrade_e = new ComplexReaction("degrade_e", 0.0004);
        degrade_e.addReactant("E", 1);
        ComplexReaction degrade_es = new ComplexReaction("degrade_es", 0.000001);
        degrade_es.addReactant("ES", 1);
        ComplexReaction complex = new ComplexReaction("complex", 0.0001);
        complex.addReactant("E", 1);
        complex.addReactant("S", 1);
        complex.addProduct("ES", 1);

        addReaction(create_e);
        addReaction(create_s);
        addReaction(degrade_s);
        addReaction(degrade_e);
        addReaction(degrade_es);
        addReaction(complex);
    }

    public void initialise0(){
        addSpecies("E", 0);
        addSpecies("S", 0);
        addSpecies("Q", 0);
        addSpecies("ESQ", 0);

        ComplexReaction create_e = new ComplexReaction("create_e", 0.1);
        create_e.addProduct("E", 1);
        ComplexReaction create_s = new ComplexReaction("create_s", 0.08);
        create_s.addProduct("S", 1);
        ComplexReaction create_q = new ComplexReaction("create_q", 0.02);
        create_q.addProduct("Q", 1);
        ComplexReaction degrade_s = new ComplexReaction("degrade_s", 0.001);
        degrade_s.addReactant("S", 1);
        ComplexReaction degrade_e = new ComplexReaction("degrade_e", 0.0004);
        degrade_e.addReactant("E", 1);
        ComplexReaction degrade_esq = new ComplexReaction("degrade_esq", 0.00001);
        degrade_esq.addReactant("ESQ", 1);
        ComplexReaction complex = new ComplexReaction("complex", 0.01);
        complex.addReactant("E", 1);
        complex.addReactant("S", 1);
        complex.addReactant("Q", 1);
        complex.addProduct("ESQ", 1);

        addReaction(create_e);
        addReaction(create_s);
        addReaction(create_q);
        addReaction(degrade_s);
        addReaction(degrade_e);
        addReaction(degrade_esq);
        addReaction(complex);
    }

    public void initialise1(){
        addSpecies("E", 0);
        addSpecies("S", 0);
        addSpecies("ES", 0);

        ComplexReaction create_e = new ComplexReaction("create_e", 0.1);
        create_e.addProduct("E", 1);
        ComplexReaction create_s = new ComplexReaction("create_s", 0.1);
        create_s.addProduct("S", 1);
        ComplexReaction complex = new ComplexReaction("complex", 0.01);
        complex.addReactant("E", 1);
        complex.addReactant("S", 1);
        complex.addProduct("ES", 1);

        addReaction(create_e);
        addReaction(create_s);
        addReaction(complex);
    }

    public void initialise2(){
        addSpecies("E", 10000);
        addSpecies("S", 5000);
        addSpecies("ES", 5);

        ComplexReaction association = new ComplexReaction("association", 0.1);
        association.addReactant("E", 2);
        association.addReactant("S", 1);
        association.addProduct("ES", 1);

        addReaction(association);
    }
    public void initialise3(){
        addSpecies("E", 10000);
        addSpecies("S", 5000);
        addSpecies("ES", 5);

        ComplexReaction association = new ComplexReaction("association", 0.1);
        association.addReactant("E", 2);
        association.addReactant("S", 1);
        association.addProduct("ES", 1);

        ComplexReaction degrade_e = new ComplexReaction("degrade_e", 1);
        degrade_e.addReactant("E", 1);

        ComplexReaction degrade_s = new ComplexReaction("degrade_s", 1);
        degrade_s.addReactant("S", 1);

        ComplexReaction produce_e = new ComplexReaction("produce_e", 0.3);
        produce_e.addProduct("E", 1);

        ComplexReaction produce_s = new ComplexReaction("produce_s", 0.2);
        produce_s.addProduct("S", 1);

        addReaction(association);
        addReaction(degrade_e);
        addReaction(degrade_s);
        addReaction(produce_e);
        addReaction(produce_s);
    }
    public void initialise4(){
        addSpecies("E", 10);
        addSpecies("S", 583);
        addSpecies("ES", 5);
        addSpecies("P", 13);
        addSpecies("Q", 13);
        addSpecies("PQ", 13);

        ComplexReaction association = new ComplexReaction("association", 0.1);
        association.addReactant("E", 1);
        association.addReactant("S", 1);
        association.addProduct("ES", 1);

        ComplexReaction dissociation = new ComplexReaction("dissociation", 0.1);
        dissociation.addReactant("ES", 1);
        dissociation.addProduct("E", 1);
        dissociation.addProduct("S", 1);

        ComplexReaction production = new ComplexReaction("production", 0.1);
        production.addReactant("ES", 1);
        production.addProduct("E", 1);
        production.addProduct("P", 1);

        ComplexReaction appearance = new ComplexReaction("production", 0.1);
        appearance.addProduct("Q", 1);

        ComplexReaction complex = new ComplexReaction("production", 0.1);
        complex.addReactant("Q", 1);
        complex.addReactant("P", 1);
        complex.addProduct("PQ", 1);

        addReaction(association);
        addReaction(dissociation);
        addReaction(production);
        addReaction(appearance);
        addReaction(complex);
    }

    Exporter exporter = new Exporter("/home/jonny/desktop/", "gillespie");
    int export_period = 50;
    int end_time = 100000;

    int count = 0;
    public void run(){
        exporter.init(null);
        for(String chemical : species.keySet())
            exporter.print(chemical);
        exporter.println();
        double dt = 0;

        for(int t = 0; t <= end_time; t += dt){

            // generate two random numbers
            double r1 = Math.random();
            double r2 = Math.random();

            // for all reactions, find the probability of one occuring
            double[] probability = new double[reactions.size()];
            int n = 0;
            for(Map.Entry<String, ComplexReaction> reaction : reactions.entrySet()){
                probability[n] = reaction.getValue().getRate();
                if(reaction.getValue().hasReactants())
                    for(String reactant :  reaction.getValue().getReactantList())
                      probability[n] *= species.get(reactant);
                n++;
            }
            double total_probablity = 0;
            for(int j = 0; j < probability.length; j++)
                total_probablity += probability[j];

            dt = (1 / total_probablity) * Math.log(1 / r1);

            double lower_bounds = 0;
            double upper_bounds = 0;

            // find which reaction occurs
            int m = 0;
            for(Map.Entry<String, ComplexReaction> reaction : reactions.entrySet()){
                lower_bounds = upper_bounds;
                upper_bounds = 0;
                for(int k = 0; k <= m; k++)
                    upper_bounds += probability[k];
                upper_bounds /= total_probablity;
                m++;
                if(r2 >= lower_bounds && r2 < upper_bounds)
                    reaction.getValue().run(species);
            }


            if(count++ % export_period != 0)
                continue;

            for(String chemical : species.keySet())
                exporter.print(String.valueOf(species.get(chemical)));
            exporter.println();
        }

        exporter.finish();
    }


    public void addSpecies(String id, double amount){
        if(species == null)
            species = new HashMap<>();
        species.put(id, amount);
    }

    public void addReaction(ComplexReaction reaction){
        if(reactions == null)
            reactions = new HashMap<>();
        reactions.put(reaction.getId(), reaction);
    }


}
