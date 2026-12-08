package com.example.inventory_service.service;

import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class InventoryService {
    private final Map<Long, Integer> inventory = new HashMap<>();
    
    public InventoryService(){
        inventory.put(101L, 10);
        inventory.put(102L, 20);
        inventory.put(103L, 50);
        inventory.put(104L, 0);
        inventory.put(105L, 100);
    }
    
    public boolean isInStock(Long productId, int quantity){
        int availablestock = inventory.getOrDefault(productId, 0);
        return quantity > 0 && availablestock >= quantity;
    }
}
