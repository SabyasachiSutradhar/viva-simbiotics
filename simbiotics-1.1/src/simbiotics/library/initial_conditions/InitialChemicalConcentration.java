package simbiotics.library.initial_conditions;

import simbiotics.plugs.interfaces.iInitialCondition;
import simbiotics.core.model.World;

/**
 * Created by jonny on 09/11/17.
 */
public class InitialChemicalConcentration extends InitialCondition {

    public String chemical_id = "";
    public double concentration = 0;
    public double[] position = new double[3];

    public InitialChemicalConcentration(){
        super("initial_chemical_concentration");
    }
    public InitialChemicalConcentration(String chemical_id, double concentration, double[] position){
        this();
        this.chemical_id = chemical_id;
        this.concentration = concentration;
        this.position = position;
    }

    @Override
    public void run(World world){
        world.setExtracellularConcentration(chemical_id, concentration, position);
    }

    @Override
    public iInitialCondition getCopy(){
        InitialChemicalConcentration initial = new InitialChemicalConcentration(chemical_id, concentration, position);
        initial.initial_condition_id = initial_condition_id;
        initial.initial_condition_key = initial_condition_key;
        return initial;
    }
}
