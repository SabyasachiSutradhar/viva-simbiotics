package simbiotics.library.behaviour.grn.genes;

import simbiotics.plugs.interfaces.iCopiable;

/**
 Created by jonny on 27/06/16. */
public class MrnaProteinData implements iCopiable {
    public double mrna;
    public double protein;

    public MrnaProteinData(){}
    public MrnaProteinData(double mrna, double protein){
        this.mrna = mrna;
        this.protein = protein;
    }

    @Override
    public iCopiable getCopy(){
        return new MrnaProteinData(mrna, protein);
    }
    public iCopiable divide(double volume_ratio){
        double new_mrna = mrna * (1 - volume_ratio);
        double new_protein = protein * (1 - volume_ratio);
        mrna *= volume_ratio;
        protein *= volume_ratio;
        return new MrnaProteinData(new_mrna, new_protein);
    }
}
