package simbiotics.library.devices.chemicals.grid_samples;

import cx3dp.physics.diffusion.AbstractDiffusionNode;
import cx3dp.physics.diffusion.DiffusionNodeManager;
import simbiotics.utils.orientation.Axis;
import simbiotics.plugs.base.Exporter;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iState;
import simbiotics.core.model.World;
import simbiotics.library.devices.chemicals.GridSampler;
import simbiotics.library.structures.Pair;
import simbiotics.library.structures.Position;
import simbiotics.utils.tools.model_encoding.Encoding;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 02/09/17.
 */
public class GridPositionalSample implements iGridSample<HashMap<String, HashMap<Position, Pair<Double, Double>>>> {

    public String chemical_id;
    public boolean interpolated;
    public HashMap<String, HashMap<Position, Pair<Double, Double>>> last_image;

    public GridPositionalSample(){
        this(null, false);
    }

    public GridPositionalSample(String chemical_id){
        this(chemical_id, false);
    }

    public GridPositionalSample(String chemical_id, boolean interpolated){
        this.chemical_id = chemical_id;
        this.interpolated = interpolated;
    }


    public String getName(){
        return "positional";
    }

    @Override
    public HashMap<String, HashMap<Position, Pair<Double, Double>>> takeSample(Encoding encoding){

        GridSampler criteria = encoding.getData("exporter");
        ArrayList<String> chemical_species = null;
        if(chemical_id != null){
            chemical_species = new ArrayList();
            chemical_species.add(chemical_id);
        }else{
            chemical_species = World.getInstance().getChemicalSpecies();
        }

        HashMap<String, HashMap<Position, Pair<Double, Double>>> total_image = new HashMap<>();

        for(int chemical_index = 0; chemical_index < chemical_species.size(); chemical_index++){
            String chemical_id = chemical_species.get(chemical_index);
            HashMap<Position, Pair<Double, Double>> field_image = new HashMap<>();
            for(int i = 0; i < (criteria.planeLock(Axis.X) ? 1 : (criteria.getLimit()[0] / criteria.resolution[0]) * 2); i++){
                for(int j = 0; j < (criteria.planeLock(Axis.Y) ? 1 : (criteria.getLimit()[1] / criteria.resolution[1]) * 2); j++){
                    for(int k = 0; k < (criteria.planeLock(Axis.Z) ? 1 : (criteria.getLimit()[2] / criteria.resolution[2]) * 2); k++){
                        double[] position = new double[criteria.axes.length];
                        position[0] = criteria.planeLock(criteria.axes[0]) ? criteria.getPlane(criteria.axes[0]) : (i * criteria.resolution[0]) - criteria.getLimit()[0] + 1;
                        position[1] = criteria.planeLock(criteria.axes[1]) ? criteria.getPlane(criteria.axes[1]) : (j * criteria.resolution[1]) - criteria.getLimit()[1] + 1;
                        position[2] = criteria.planeLock(criteria.axes[2]) ? criteria.getPlane(criteria.axes[2]) : (k * criteria.resolution[2]) - criteria.getLimit()[2] + 1;
                        Position calculated_position = new Position(position);

                        ArrayList<iAgent> cells = null;
                        ArrayList<AbstractDiffusionNode> diffusion_nodes = DiffusionNodeManager.getInstance().getAllDiffusionLeaves();

                        for(AbstractDiffusionNode diffusion_node : diffusion_nodes)
                            if(diffusion_node.contains(position))
                                cells = diffusion_node.getCells();

                        double total = 0;
                        int n = 0;
                        if(cells == null)
                            continue;

                        for(iAgent cell : cells){
                            iState state = cell.getState(this.chemical_id);
                            if(state == null)
                                continue;

                            total += (double)state.getValue();
                            n++;
                        }

                        double result = total;
                        result = Double.isNaN(result) ? 0.0 : result;

                        field_image.put(calculated_position, new Pair(result, result));
                    }
                }
            }
            total_image.put(chemical_species.get(chemical_index), field_image);
        }
        last_image = total_image;
        return total_image;
    }

    public void encodeImage(Encoding encoding){
        GridSampler criteria = encoding.getData("exporter");

        HashMap<String, HashMap<Position, Pair<Double, Double>>> total_image = takeSample(encoding);

        for(Map.Entry<String, HashMap<Position, Pair<Double, Double>>> chemical_image : total_image.entrySet()){
            String chemical_id = chemical_image.getKey();
            Exporter exporter = new Exporter(criteria.getOriginalFilepath(), (criteria.include_exporter_name ? criteria.exporter_id + "_" : "") + getName() + "_" + chemical_id + "_" + World.getInstance().getWorldTime());
            exporter.init(criteria.getModel());
            exporter.print("X");
            exporter.print("Y");
            exporter.print("Z");
            exporter.print("concentration");
            exporter.print("quantity");
            exporter.println();

            for(Map.Entry<Position, Pair<Double, Double>> position : chemical_image.getValue().entrySet()){
                exporter.print(String.valueOf(position.getKey().getX()));
                exporter.print(String.valueOf(position.getKey().getY()));
                exporter.print(String.valueOf(position.getKey().getZ()));
                exporter.print(String.valueOf(position.getValue().getKey()));
                exporter.print(String.valueOf(position.getValue().getValue()));
                exporter.println();
            }
            exporter.finish(true, false);
        }
    }

}
