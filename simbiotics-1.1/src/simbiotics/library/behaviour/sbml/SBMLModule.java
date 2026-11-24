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

package simbiotics.library.behaviour.sbml;

import cx3dp.physics.diffusion.AbstractDiffusionNode;
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import org.sbml.libsbml.*;
import simbiotics.library.chemistry.Chemical;
import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.core.model.World;
import jp.ac.keio.bio.fun.libsbmlsim.*;
import simbiotics.library.morphologies.CapsularBody;
import simbiotics.utils.files.FileManager;
import simbiotics.core.engine.Constants;
import simbiotics.utils.tools.Cloner;

import java.util.ArrayList;

/**
 * Created by jonny on 30/06/15.
 */
public class SBMLModule extends Behaviour {

    // sbml model associated with this module
    private SBMLDocument document;
    public String sbml_file = "";
    private double last_update_time;
    public double time_step  = Constants.get("TIME_STEP") * 5;
    public double sbml_time_step  = Constants.get("TIME_STEP");
    private int print_interval;
    public int solver;
    private double compartment_volume;
    public double volume_conversion_factor = 1e15;
    public boolean use_extracellular_chemicals = false;

    // chemical species associated with this SBML module
    private ArrayList<String> compartments;
    private ArrayList<String> substance_species;

    public SBMLModule(){
        super();
        this.behaviour_type = "sbml";
        this.time_step = Constants.get("TIME_STEP") * 5;
        this.sbml_time_step = Constants.get("TIME_STEP");
        this.print_interval = 1;
        this.volume_conversion_factor = 1e15;

    }

    /**
     * Constructor, which loads the
     * @param sbml_file
     * @param time_step
     * @param sbml_time_step
     */
    public SBMLModule(String sbml_file, double time_step, double sbml_time_step){
        super();
        this.behaviour_type = "sbml";
        this.sbml_file = sbml_file;
        this.time_step = time_step;
        this.sbml_time_step = sbml_time_step;
        this.print_interval = 1;
        this.volume_conversion_factor = 1e15;
        this.solver = libsbmlsimConstants.MTHD_RUNGE_KUTTA_FEHLBERG_5;
        this.document = new SBMLReader().readSBML(sbml_file);
    }

    /**
     * Get a copy of the SBML module
     * @return  the new copy
     */
    public iBehaviour getCopy() {
        SBMLModule sbml_module = new SBMLModule(sbml_file, time_step, sbml_time_step);
        sbml_module.volume_conversion_factor = volume_conversion_factor;
        sbml_module.solver = solver;
        sbml_module.use_extracellular_chemicals = use_extracellular_chemicals;
        return Cloner.cloneBehaviour(sbml_module, this);
    }

    /**
     * Load an SBML model
     */
    public void loadSBML(){
        loadCompartmentsFromSBML();
        loadSubstancesFromSBML();
    }

    public void setAgent(iAgent cell){
        super.setAgent(cell);
        loadSBML();
        if(cell.getBody().getBodyType().equals("singular")){
            cell.getGeometry().setDiameterByTargetVolume(compartment_volume * volume_conversion_factor, true);
            cell.getGeometry().setBirthDiameterByTargetVolume(compartment_volume * volume_conversion_factor);
        }else{
            ((CapsularBody)cell.getBody()).setLengthByTargetVolume(compartment_volume * volume_conversion_factor);
            ((CapsularBody)cell.getBody()).setBirthLengthByTargetVolume(compartment_volume * volume_conversion_factor);
            ((CapsularBody)cell.getBody()).setMassByTargetVolume(compartment_volume * volume_conversion_factor);
        }
        if(solver == 0)
            loadDefaultSolver();
    }

    public void loadDefaultSolver(){
        this.solver = libsbmlsimConstants.MTHD_RUNGE_KUTTA;
    }

    /**
     * Run module calculations
     **/
    public void run(){

        double time = World.getInstance().getWorldTime();

        if(time < last_update_time + time_step)
            return;

        last_update_time = time;

        // update the SBML model from the cell state
        updateSBML();

        // run the SBML simulation
        myResult sbml_result = libsbmlsim.simulateSBMLFromString(document.toSBML(), time_step, sbml_time_step, print_interval, 0, solver, 0);

        // update the SBML model with the previous result (to set initial chemical amounts to be equal to the previous result)
        updateSBMLFromResult(sbml_result);
        sbml_result.delete();

        // update the cell state from the SBML model
        updateFromSBML();
    }

    /**
     * Apply the module calculations (updated population synchronously)
     */
    public void apply(){
/*
        if(cell.getBody().getIntracellularConcentration("S2") > 0){
            System.out.println("internal: " + cell.getBody().getIntracellularChemicals().get("S2").getQuantity());
            System.out.println("external: " + cell.getBody().getExtracellularChemicals().get("S2").getQuantity());
        }

        if(cell.getBody().getIntracellularConcentration("S2") > 0.1)
            cell.setColor(new Color(84, 130, 200, 150));
*/
    }

    /**
     * Update the SBML model document from the cell state
     */
    public void updateSBML(){
        updateCompartments();
        updateChemicals();
    }

    /**
     * Update the compartments
     */
    public void updateCompartments(){
        for(String compartment : compartments)
            document.getModel().getCompartment(compartment).setSize(compartment_volume = agent.getBody().getVolume() / volume_conversion_factor);
    }

    /**
     * Update the chemical/substance species
     */
    public void updateChemicals(){
        for(String species : substance_species){
            double concentration = 0;
            if(use_extracellular_chemicals)
                concentration = agent.getBody().getExtracellularConcentration(species);
            else
                concentration = agent.getBody().getIntracellularChemicals().get(species).getFutureQuantity() / compartment_volume;
            if(Double.isNaN(concentration))
                continue;
            document.getModel().getSpecies(species).setInitialConcentration(concentration);
        }
    }

    /**
     * Update the SBML document from a given SBML result - in order to update model for next iteration
     *
     * @param previous_result   the result of the previous SBML run
     */
    public void updateSBMLFromResult(myResult previous_result){
        for(int i = 0; i < substance_species.size(); i++){
            String species = substance_species.get(i);
            double concentration = previous_result.getSpeciesValueAtIndex(species, (int)(time_step / sbml_time_step));
            if(Double.isNaN(concentration))
                continue;
            document.getModel().getSpecies(species).setInitialConcentration(concentration);

        }
    }

    /**
     * Update the cell state from the SBML model document
     */
    public void updateFromSBML(){
        for(String species : substance_species){
            double concentration = document.getModel().getSpecies(species).getInitialConcentration();
            if(Double.isNaN(concentration))
                continue;
            if(use_extracellular_chemicals){
                AbstractDiffusionNode node = PartitionManagerResolver.I().getByCoordinate(agent.getPosition()).getDiffusionNode().getDiffusionNodeByPosition(agent.getPosition());
                agent.getBody().getExtracellularChemicals().get(species).setConcentration(concentration, node);
            }else
                agent.getBody().getIntracellularChemicals().get(species).setConcentration(concentration, agent.getGeometry().getVolume() / volume_conversion_factor);
        }
    }

    /**
     * Get all of the compartments associated with an SBML file
     */
    public void loadCompartmentsFromSBML(){

        // initialise the chemical species map
        compartments = new ArrayList<>();

        // get all of the species from the SBML document
        ListOfCompartments compartment_list = document.getModel().getListOfCompartments();
        for(int i = 0; i < compartment_list.size(); i++){
            Compartment compartment = compartment_list.get(i);
            compartments.add(compartment.getId());
            compartment_volume = compartment.getVolume();
        }
    }

    /**
     * Get all of the chemical species associated with an SBML file
     */
    public void loadSubstancesFromSBML(){

        // initialise the chemical species map
        substance_species = new ArrayList<>();

        // get all of the species from the SBML document
        ListOfSpecies species = document.getModel().getListOfSpecies();
        for(int i = 0; i < species.size(); i++) {
            Species sbml_species = species.get(i);
            sbml_species.setConstant(false);
            sbml_species.setBoundaryCondition(false);

            String species_id = sbml_species.getId();
            double initial_amount = sbml_species.getInitialAmount();
            double initial_concentration = sbml_species.getInitialConcentration();
            if(initial_amount == 0.0)
                initial_amount = initial_concentration * compartment_volume;
            if(Double.isNaN(initial_amount))
                initial_amount = 0;

            Chemical chemical = new Chemical(species_id, 0.0, 0.0, false);
            if(!World.getInstance().getChemicalSpecies().contains(species_id))
                World.getInstance().installChemicalSpecies(chemical);

            if(!agent.getGeometry().getIntracellularChemicals().containsKey(species_id)) {
                Chemical intracellular_chemical = chemical.getCopy();
                agent.getGeometry().addIntracellularChemical(intracellular_chemical);
            }
            agent.getGeometry().getIntracellularChemicals().get(species_id).setQuantity(initial_amount);
            substance_species.add(species_id);
        }
    }

    /**
     * Write the SBML result to a .csv file
     *
     * @param result        the SBML result object
     * @param file_name     the file name to be written
     */
    public void writeResultToFile(myResult result, String file_name){
        if(FileManager.fileExists(file_name))
            mergeFiles(result, file_name);
        libsbmlsim.write_csv(result, file_name);
    }

    public void mergeFiles(myResult result, String file_name){

    }

    public void setVolumeConversionFactor(double volume_conversion_factor){
        this.volume_conversion_factor = volume_conversion_factor;
    }
}
