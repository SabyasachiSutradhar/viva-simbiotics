
from kivy.app import App
from qWidgets import *
from qTreeWidgets import *

import json
import random
class qTreeManager(object):
	
    def __init__(self, model_editor):
		self.model_editor = model_editor
	
    def addNodeToTree(self, tree_obj, text, path, is_open, colour):
		app = App.get_running_app()
		button = TreeViewButton(text=text, name="tree_label", font_size=app.fontsize("tree_font_size"), path=path, color_selected=colour, is_open=is_open)
		if path:
			split_path = path.split("/")
			if len(split_path) > 1:
				node = self.getNodeByTextFrom(split_path[-2], tree_obj)
				tree_obj.add_node(button, node)
				return
		tree_obj.add_node(button)
	

    def loadJSONIntoTree(self, json_data, the_tree, tree_object, key=None, button_type=None, max_depth=0):
		app = App.get_running_app()
		original_tree = the_tree
		the_tree = self.generateTree(json_data)
		if key:
			the_tree = self.getEntryFrom(key, the_tree)
        
		if not the_tree:
			self.closePopup()
			self.open_popup("custom_"+str(key))
			print "Could not load JSON tree... so opening a custom popup for key [custom_"+str(key)+"]"
			return
        
		self.populateTreeRecursively(tree_object, None, the_tree, "", True, button_type, max_depth)          
		return tree_object, the_tree, original_tree
		    
    def generateTree(self, root):
		try:
			with open(root) as data_file:
				tree = json.load(data_file)
				tree = qUtility.remove_empty_from_dict(tree)
				return tree
		except Exception, e:
				print e
				print "Error! Could not load the json data file["+str(root)+"] - It either doesn't exist or is malformed."
				alert = AlertPopup()
				alert.size_hint = (0.8, 0.2)
				alert.the_text.text = "Could not load the json data file["+str(root)+"] - Either it is not a model file, it doesn't exist, or the file is malformed."
				alert.open()
				return False
		return True  
		
    def openAllParents(self, node):
		if not node:
			return
		#	self.model_editor.model_edit_tree_obj.toggle_node(node)
		self.openParentsRecurisvely(node, node.parent_node)
			
    def openParentsRecurisvely(self, node, parent=None):
		if not parent:
			return
		if parent.text == "Model" or parent.text == "Config":
			return
		if isinstance(parent, TreeView):
			return
		if not parent.is_open:
			self.model_editor.model_edit_tree_obj.toggle_node(parent)
		self.openParentsRecurisvely(parent, parent.parent_node)
	
    def getNodeByText(self, text, max_depth=100):
		for node in self.model_editor.model_edit_tree_obj.iterate_all_nodes():
			if node.text.replace(" ","") == text.replace(" ","") and node.level <= max_depth:
				return node
		return None
	
    def getNodeByTextFrom(self, text, tree_obj, max_depth=100):
		for node in tree_obj.iterate_all_nodes():
			if node.text.replace(" ","") == text.replace(" ","") and node.level <= max_depth:
				return node
		return None
				
    def selectNodeByNameAndPath(self, name, path, tree):
		parent_name = path.split("/")[-1]
		for node in tree.iterate_all_nodes():
			if node.text == name:
				if node.parent_node:
					if node.parent_node.text == parent_name:
						tree.select_node(node)
						self.openAllParents(node)
						self.model_editor.selected = node
						node.on_touch_down(None)
		  			
    def getSelectedTreeIndex(self, tree):
		if not tree.selected_node:
			return "empty"
		target = tree.selected_node.text
		target_parent = None
		if hasattr(tree.selected_node.parent_node, "text"):
			target_parent = tree.selected_node.parent_node.text
		index = 0
		for node in tree.iterate_open_nodes():
			if node.text == target:
				print "selected: " + str(target)
				print "target parent :" + str(target_parent)
				print "found parent:" + str(node.parent_node)
				if (not hasattr(node.parent_node, "text")) or not target_parent:
					return index
				print "parent text:" + str(node.parent_node.text)
				if node.parent_node.text == target_parent:
					return index
			index = index + 1
		return None

			   
    def getCollectionEntry(self, root, path, depth):
        if root == None:
			print "GetCollectionEntry error ! The root is null"
			return []
			
        for i in range(len(root)):
            target = path[depth]
            
            inter = root[i]
            if len(inter) == 0:
                continue

            if(inter["id"] == target):
                if not "data" in inter:
                    continue
                root = inter["data"]
                if target == path[len(path)-1]:
                    return inter
                else:
                    return self.getCollectionEntry(root, path, depth+1)

    def getCollection(self, root, path, depth):
        for i in range(len(root)):
            if depth >= len(path):
                return
            target = path[depth]
            
            inter = root[i]
            if len(inter) == 0:
                continue
                
            if(inter["id"] == target):
                if not "data" in inter:
                    continue
                root = inter["data"]
                if target == path[len(path)-1]:
                    return inter["data"]
                else:
                    return self.getCollection(root, path, depth+1)

    def recursivelyUpdateID(self, root, path, value, depth):
        for i in range(len(root)):

            target = path[depth]
            
            inter = root[i]
            if len(inter) == 0:
                continue

            if(inter["id"] == target):
                if target == path[len(path)-1]:
                    inter["id"] = value
                   # self.refreshTree()
                    return True
                else:
                    if not "data" in inter:
                        continue
                    root = inter["data"]
               
                    return self.recursivelyUpdateID(root, path, value, depth+1)
                       
        return False
        
    def recursivelyUpdate(self, root, path, value, depth):
        if not root:
			if isinstance(root, list):
				return
			print "TreeManager.recursivelyUpdate () Error! The root is ["+str(root)+"] null for [path="+str(path)+", value="+str(value)+", depth="+str(depth)+"]"
			return
			
        for i in range(len(root)):

            target = path[depth]
            
            
            try:
				inter = root[i]
            except Exception, e:
				print "TreeManager.recursivelyUpdate() Error! The root ["+str(root)+"] is null for [path="+str(path)+", value="+str(value)+", depth="+str(depth)+"] \n Error shown below:"
				print str(e)
				return
				
            if isinstance(inter, bool):
				print "TreeManager.recursivelyUpdate() : Error! The tree is malformed"
				return
				
            if len(inter) == 0:
                continue

			## if this is the node we're currently looking for
            if(inter["id"] == target):
				
				## get its data (skip if there isn't any)
                if not "data" in inter:
                    continue
                root = inter["data"]
                if root == None:
					continue
					
				## BASE CASE: if this is the final node (that exists at the end of the path we're seeking), we've found it, update it with the value!
                if target == path[len(path)-1]:
                    inter["data"] = value
                    return True
                    
                ## RECURSIVE CASE: if this isn't the final node, then search the next part of the path
                else:
                    return self.recursivelyUpdate(root, path, value, depth+1)
                       
        return False
    
    def removekey(self, d, key):
        r = dict(d)
        del r[key]
        return r

    def removeEntry(self, key, to_remove):

        print "Trying to remove: key["+str(key)+"], to_remove["+str(to_remove)+"]"
        to_remove = to_remove.encode("utf-8")
        key = key.encode("utf-8")
        tokens = key.split("/")
        tokens = list(filter(None, tokens))
        length = len(tokens)
        app = App.get_running_app()

        the_collection = self.getCollection(self.model_editor.master_tree["data"], tokens, 0)

        if not the_collection:
            return

        the_object_to_remove = None
        for i in range(len(the_collection)):
            if not the_collection[i]:
                continue
            if(the_collection[i]["id"] == to_remove):
                the_object_to_remove = the_collection[i]
                break
        if the_object_to_remove:
            the_collection.remove(the_object_to_remove)
            
    def removeEntryFrom(self, key, to_remove, the_list):

        print "Trying to remove: key["+str(key)+"], to_remove["+str(to_remove)+"]"
        to_remove = to_remove.encode("utf-8")
        key = key.encode("utf-8")
        tokens = key.split("/")
        tokens = list(filter(None, tokens))
        length = len(tokens)
        app = App.get_running_app()

        the_collection = self.getCollection(the_list, tokens, 0)

        if not the_collection:
            return

        the_object_to_remove = None
        for i in range(len(the_collection)):
            if not the_collection[i]:
                continue
            if(the_collection[i]["id"] == to_remove):
                the_object_to_remove = the_collection[i]
                break
        if the_object_to_remove:
            the_collection.remove(the_object_to_remove)

    def appendEntry(self, key, value):
        key = key.encode("utf-8")
        tokens = key.split("/")
        length = len(tokens)

        the_collection = self.getCollection(self.model_editor.master_tree["data"], tokens, 0)
        
        if isinstance(the_collection, basestring) or isinstance(the_collection, int) or isinstance(the_collection, float):
			print "AppendEntry error ! You can not add an item to this entry, as it is a primitive type (text or a number), rather than a container"
			return
			
        if the_collection is None:
			print "AppendEntry error! The target was null"
			the_popup = AlertPopup()
			the_popup.size_hint = (0.75, 0.2)
			the_popup.title = "Notification"
			the_popup.the_text.text = "There was an error appending to the model, please press escape and try again"
			the_popup.open()
			return
			
        the_collection.append(value)

    def updateEntryID(self, key, value):
        if key == None or value == None:
           return
        if key == "None" or value == "None":
           return

        key = key.encode("utf-8")
        if isinstance(value, basestring):
            value = value.encode("utf-8")
            
        tokens = key.split("/")
        length = len(tokens)

        self.recursivelyUpdateID(self.model_editor.master_tree["data"], tokens, value, 0)

    def updateEntry(self, key, value):
        if key == None or value == None:
           return
        if key == "None" or value == "None":
           return

        key = key.encode("utf-8")
        key = key.replace(" ", "")
        if isinstance(value, basestring):
            value = value.encode("utf-8")
        tokens = key.split("/")
        length = len(tokens)
        self.recursivelyUpdate(self.model_editor.master_tree["data"], tokens, value, 0)
    
    def updateEntryIn(self, key, value, tree):
        if key == None or value == None:
           return
        if key == "None" or value == "None":
           return

        key = key.encode("utf-8")
        if isinstance(value, basestring):
            value = value.encode("utf-8")
        tokens = key.split("/")
        length = len(tokens)

        self.recursivelyUpdate(tree, tokens, value, 0)
        
    def getEntry(self, key):
        if not key:
			return
        key = key.encode("utf-8")
        tokens = key.split("/")
        length = len(tokens)
        return self.getCollectionEntry(self.model_editor.master_tree["data"], tokens, 0)

    def getEntryData(self, key):
        if not key:
			return
        key = key.encode("utf-8")
        tokens = key.split("/")
        length = len(tokens)
        entry = self.getCollectionEntry(self.model_editor.master_tree["data"], tokens, 0)
        if not entry:
			return []
        return entry.get('data')

    def getEntryFrom(self, key, the_tree):
        if not key:
			return
        key = key.encode("utf-8")
        tokens = key.split("/")
        length = len(tokens)
        if not isinstance(the_tree, dict):
			print "GetEntryFrom error ! The tree object is not a dictionary, returning an empty dictionary"
			return {}
        tree_data = the_tree["data"];
        return self.getCollectionEntry(tree_data, tokens, 0)
        
    def getEntryDataFrom(self, key, tree):
        if not key:
			return
			
        key = key.encode("utf-8")
        tokens = key.split("/")
        length = len(tokens)
        entry = self.getCollectionEntry(tree["data"], tokens, 0)
        if not entry:
			return []
        return entry.get('data')
            
    def appendEntryIn(self, key, value, data):
        if not key:
			return
        key = key.encode("utf-8")
        tokens = key.split("/")
        length = len(tokens)

        tokens = list(filter(None, tokens))
        if isinstance(data, dict):
			data = data.get('data')
        the_collection = self.getCollection(data, tokens, 0)
        the_collection.append(value)
        return data


 ########################################
 
    def alreadyExistsInPath(self, key, sub_path, module_id, tree):
		return self.alreadyExistsIn(key, sub_path+module_id, tree)
		    
    def alreadyExistsIn(self, key, path, tree, x=0):
        the_entry = self.getEntryFrom(path, tree)
		
        if x > 10:
			return False
        if not the_entry:
			path = path.replace(self.model_editor.model_file+"/", "")
			return self.alreadyExistsIn(key, path, tree, x+1)
		
        existing_objects = the_entry.get('data')
		
			
        for existing_obj in existing_objects:
            existing_key = existing_obj.get('id')
            if existing_key.replace(" ","") == key.replace(" ",""):
                return True
		
        return False
        
    def alreadyExists(self, key, path, data):
		the_entry = self.getEntryFrom(path.replace("/", ""), self.model_editor.model_tree)

		if not the_entry:
			full_path = data.replace(self.model_editor.model_file+"/", "")
			the_entry = self.getEntryFrom(full_path, self.model_editor.model_tree)
            
		existing_objects = the_entry.get('data')
		
		for existing_obj in existing_objects:
			existing_key = existing_obj.get('id')
			if existing_key == key:
				return True
		
		return False




    def populateTreeRecursively(self, tree_view, parent, node, path="", show_value_in_text=False, button_type=None, max_depth=0, current_depth=0):
        tree_node = None
        button = None


        if isinstance(node, int) or (node is None) or isinstance(node, str) or isinstance(node, basestring) or isinstance(node, float):
            return
			
        if len(node) == 0:
			return
			
        app = App.get_running_app()
        
        if 'id' in node:
            the_text = node['id']
            if 'data' not in node:	
                return

            the_data = node['data']
            
            if isinstance(the_data, int) or (the_data is None) or isinstance(the_data, str) or isinstance(the_data, basestring) or isinstance(the_data, float):
                if show_value_in_text:
                    the_text += ": " + str(node['data'])

            is_open = False
            if the_text in self.model_editor.open_nodes:
                is_open = True

            button = TreeViewButton(text=the_text, name="tree_label", font_size=app.fontsize("tree_font_size"), path=path, color_selected=[0.8, 0,95, 0.95, 1], is_open=is_open, on_touch_down=self.model_editor.touchModel)
            if button_type:
                if button_type == "load_walkthrough_button":
					button = LoadWalkthroughButton(text=the_text, font_size=app.fontsize("tree_font_size"), name="tree_label", path=path, color_selected=[0.8, 0,95, 0.95, 1], is_open=is_open)
                if button_type == "load_example_bench_button":
					button = LoadExampleBenchButton(text=the_text, font_size=app.fontsize("tree_font_size"), name="tree_label", path=path, color_selected=[0.8, 0,95, 0.95, 1], is_open=is_open)
                if button_type == "load_example_button":
                    button = LoadExampleButton(text=the_text, font_size=app.fontsize("tree_font_size"), name="tree_label", path=path, color_selected=[0.8, 0,95, 0.95, 1], is_open=is_open)
                if button_type == "select_parameter_button":
                    button = SelectParameterButton(text=the_text, font_size=app.fontsize("tree_font_size"), name="tree_label", selectable=self.model_editor.parameter_sweeper.checkIfSelectableParameter(the_text, the_data), path=path, color_selected=[0.8, 0,95, 0.95, 1], is_open=is_open)
                if button_type == "select_graph_button":
                    button = SelectGraphButton(text=the_text, font_size=app.fontsize("tree_font_size"), name="tree_label", selectable=self.model_editor.graph_manager.checkIfSelectableExporter(the_text, the_data), path=path, color_selected=[0.8, 0,95, 0.95, 1], is_open=is_open)
            
            if parent is None:
                button.is_open = True
                tree_node = tree_view.add_node(button)
            else:
                tree_node = tree_view.add_node(button, parent)
        else:
			the_popup = AlertPopup()
			the_popup.size_hint = (0.75, 0.2)
			the_popup.title = "Notification"
			the_popup.the_text.text = "This doesn't look like the correct type of file"
			the_popup.open()
			return
			
        button.background_color = self.model_editor.colour_manager.getCurrentColourScheme().getColour("tree_label_bg")

        tree_node.even_color = [0.45 + (tree_node.level/2), 0.4, 0.55, 0.04]
        tree_node.odd_color = [0.45 + (tree_node.level/2), 0.4, 0.55, 0.04]
		
        model_button_colours = True
        
		## IF WE'RE VIEWING THE LOAD EXAMPLE BOX FROM SIMBIOTICS SCREEN
        if app.root.current == "simbiotics":
			self.model_editor.colour_manager.setTreeLabelColour(tree_node, button, "simbiotics")
			model_button_colours = False
			
        if app.root.get_screen("model_edit").current_popup:
			if hasattr(app.root.get_screen("model_edit").current_popup, "popup_id"):
				## IF WERE VIEWING THE LOAD EXAMPLE BOX FROM THE MODEL EDIT SCREEN
				if app.root.get_screen("model_edit").current_popup.popup_id == "open_edit":
					self.model_editor.colour_manager.setTreeLabelColour(tree_node, button, "model_edit_tree")
					model_button_colours = False
					
				## IF WERE VIEWING AN ADD MODULE POPUP
				if app.root.get_screen("model_edit").current_popup.popup_id == "add_module_popup":
					self.model_editor.colour_manager.setTreeLabelColour(tree_node, button, "add_module_popup")
					model_button_colours = False
					
		## IF WE'RE RENDERING THE MODEL TREE	
        if model_button_colours:
			self.model_editor.colour_manager.setTreeLabelColour(tree_node, button, "model_button", the_text)
			button.color = self.model_editor.colour_manager.getCurrentColourScheme().getColour("tree_label_text")
			if not self.model_editor.isModelConfigOrARootModule(the_text, path):
				if the_text not in self.model_editor.structures.keys():
					if the_text not in self.model_editor.valid_modules:
						if not the_text == self.model_editor.model_file:
							button.color = [0.7, 0.75, 0.85, 0.95]
			
							
			if len(path.split("/")) > 2:				
				if path.split("/")[-2] in self.model_editor.valid_modules:	
					button.color = [0.8, 0.85, 0.95, 1.0]
				
			if the_text == self.model_editor.model_file:
				button.color = [0.85, 0.8, 0.75, 1.0]
					
			if the_text == "conditions" or the_text == "actions":
				if "behaviours" in path:
					button.color = [0.7, 0.75, 0.85, 0.95]
					
		## IF WE'RE SELECTING A PARAMETER FOR A PARAMETER SWEEP
        if button_type == "select_parameter_button" or button_type == "select_graph_button":
			self.model_editor.colour_manager.setTreeLabelColour(tree_node, button, "select_parameter_button")
			
		## MUTATE THE COLOURS
        button.background_color[0] = button.background_color[0] + (random.random()/40)
        button.background_color[2] = button.background_color[2] + (random.random()/30)

        button.color[0] = button.color[0] - (random.random()/25)
        button.color[1] = button.color[1] - (random.random()/25)
        
        if max_depth:
			if not max_depth == 0:
				if current_depth >= max_depth:
					return
					
        current_depth += 1
		
        if 'data' not in node:	
            return
        
        the_data = node['data']

        if isinstance(the_data, int) or (the_data is None) or isinstance(the_data, str) or isinstance(the_data, basestring) or isinstance(the_data, float):
            tree_node.value = the_data
            return
		
			
        for child_node in the_data:
            if(path == str(node['id'])):
                new_path = self.model_editor.library_path
            else:
                new_path = str(path)+str(node['id'])+"/"
                
            self.populateTreeRecursively(tree_view, tree_node, child_node, new_path, show_value_in_text, button_type, max_depth, current_depth)


    def populateTreeNotRecursive(self, tree_view, parent, node, path="", button_type=None):
        tree_node = None

        is_open = False

        app = App.get_running_app()
		
        if 'id' in node:
            the_text = node.get('id')
            
            if the_text == self.model_editor.config_file:
                is_open = False
                
            if the_text in self.model_editor.open_nodes:
                is_open = True
				
			
            button = TreeViewButton(text=the_text, name="tree_label", font_size=app.fontsize("tree_font_size"), path=path, color_selected=[0.8, 0,95, 0.95, 1], is_open=is_open, on_touch_down=self.model_editor.touchModel)
            if button_type:
                if button_type == "load_example_button":
                    button = LoadExampleButton(text=the_text, name="tree_label", font_size=app.fontsize("tree_font_size"), path=path, color_selected=[0.8, 0,95, 0.95, 1], is_open=is_open)
            button.background_color = self.model_editor.colour_manager.getCurrentColourScheme().getColour("tree_label_bg")
            button.color = self.model_editor.colour_manager.getCurrentColourScheme().getColour("tree_label_text")
		
            if parent is None:
                tree_node = tree_view.add_node(button)
            else:
                tree_node = tree_view.add_node(button, parent)
		
            if the_text == self.model_editor.config_file:
                button.color = [0.65, 0.6, 0.7, 1.0]
		
		tree_node.even_color = [0.25 - (tree_node.level/10), 0.25, 0.55, 0.1]
		tree_node.odd_color = [0.25 - (tree_node.level/10), 0.25, 0.55, 0.1]

		
        if 'data' not in node:	
            return
        
        the_data = node.get('data')


        new_path = str(path)+str(node['id'])+"/"
        if isinstance(the_data, dict):
			for key, val in the_data.iteritems():
				
				button = TreeViewButton(text=key, name="tree_label", font_size=app.fontsize("tree_font_size"), information=val, path=new_path, color_selected=[0.8, 0,95, 0.95, 1], is_open=False, on_touch_down=self.model_editor.touchModel)
				button.background_color = self.model_editor.colour_manager.getCurrentColourScheme().getColour("tree_label_bg")
				button.color = self.model_editor.colour_manager.getCurrentColourScheme().getColour("tree_label_text")
				current_node = tree_view.add_node(button, tree_node)
				current_node.even_color = [0.25 - (tree_node.level/10), 0.25, 0.55, 0.1]
				current_node.odd_color = [0.25 - (tree_node.level/10), 0.25, 0.55, 0.1]
        else:
			for entry in the_data:
				key = entry.get('id')
				val = entry.get('data')
				button = TreeViewButton(text=key, name="tree_label", font_size=app.fontsize("tree_font_size"), information=val, path=new_path, color_selected=[0.8, 0,95, 0.95, 1], is_open=False, on_touch_down=self.model_editor.touchModel)
				button.background_color = self.model_editor.colour_manager.getCurrentColourScheme().getColour("tree_label_bg")
				button.color = self.model_editor.colour_manager.getCurrentColourScheme().getColour("tree_label_text")
				current_node = tree_view.add_node(button, tree_node)
				current_node.even_color = [0.25 - (tree_node.level/10), 0.25, 0.55, 0.1]
				current_node.odd_color = [0.25 - (tree_node.level/10), 0.25, 0.55, 0.1]
