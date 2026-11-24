package simbiotics.library.devices.chemicals.grid_samples;

import cx3dp.physics.diffusion.AbstractDiffusionNode;
import cx3dp.physics.diffusion.DiffusionNodeManager;
import simbiotics.library.chemistry.Chemical;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.library.structures.Position;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * Created by jonny on 02/09/17.
 */
public class GridIntracellularConc extends GridChemicalSample {

    public GridIntracellularConc(){
        this(null, false);
    }
    public GridIntracellularConc(String substance_id){
        this(substance_id, false);
    }
    public GridIntracellularConc(String substance_id, boolean interpolated){
        super(substance_id, interpolated);
    }

    ArrayList<AbstractDiffusionNode> diffusion_nodes = new ArrayList<>();
    HashMap<Position, ArrayList<iAgent>> cell_map = new HashMap<>();
    int n = 0;
    public double execute(String chemical_id, double[] position){
        ArrayList<iAgent> cells = null;
        if(n++ == 0)
            diffusion_nodes = DiffusionNodeManager.getInstance().getAllDiffusionLeaves();

        cells = cell_map.get(new Position(position));

        if(cells == null){
            for(AbstractDiffusionNode diffusion_node : diffusion_nodes){
                if(diffusion_node.contains(position)){
                    cells = diffusion_node.getCells();
                    cell_map.put(new Position(position), cells);
                }
            }
        }

        double total = 0;
        int n = 0;
        if(cells == null)
            return 0.0;

        for(iAgent cell : cells){
            Chemical chemical = cell.getGeometry().getIntracellularChemicals().get(chemical_id);
            if(chemical == null)
                continue;

            total += chemical.getFutureQuantity();
            n++;
        }

        double result = total / n;
        return Double.isNaN(result) ? 0.0 : result;
    }


    public String getName(){
        return "intra_conc";
    }
}
