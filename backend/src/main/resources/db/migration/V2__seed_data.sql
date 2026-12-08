INSERT INTO categories (name, slug, description) VALUES
    ('Cloud Hardware', 'cloud-hardware', 'Homelab servers, networking gear, and edge compute kits'),
    ('Developer Gear', 'developer-gear', 'Mechanical keyboards, ergonomic stands, and desk essentials'),
    ('Security Tools', 'security-tools', 'Hardware security keys, privacy filters, and YubiKey accessories'),
    ('Apparel & Swag', 'apparel-swag', 'DevOps & Cloud Native hoodies, tees, and insulated bottles');

INSERT INTO products (sku, name, description, price, stock_quantity, image_url, active, category_id) VALUES
    ('HW-K8S-NODE', 'Mini Homelab K8s Node (32GB RAM)', 'Compact x86_64 node pre-validated for Proxmox, Rocky Linux, and Kubernetes homelabs.', 499.00, 14, 'https://images.unsplash.com/photo-1558494949-ef010cbdcc31?auto=format&fit=crop&w=800&q=80', TRUE, 1),
    ('HW-SWITCH-25G', 'Managed 8-Port 2.5GbE Switch', 'VLAN-capable fanless switch ideal for isolated lab bridges and storage networks.', 149.00, 22, 'https://images.unsplash.com/photo-1544197150-b99a580bb7a8?auto=format&fit=crop&w=800&q=80', TRUE, 1),
    ('DEV-MECH-75', 'Tactile 75% Mechanical Keyboard', 'Hot-swappable aluminum keyboard with QMK/VIA firmware and quiet tactile switches.', 129.00, 35, 'https://images.unsplash.com/photo-1595225476474-87563907a212?auto=format&fit=crop&w=800&q=80', TRUE, 2),
    ('DEV-DOCK-TB4', 'USB-C / Thunderbolt 4 Dev Dock', 'Dual 4K display output, 2.5Gb Ethernet, and 96W host charging in one cable.', 189.00, 18, 'https://images.unsplash.com/photo-1625842268584-8f3296236761?auto=format&fit=crop&w=800&q=80', TRUE, 2),
    ('SEC-FIDO2-KEY', 'FIDO2 / WebAuthn Hardware Security Key', 'Phishing-resistant MFA key supporting SSH resident keys, PIV, and AWS IAM.', 55.00, 60, 'https://images.unsplash.com/photo-1614064641938-3bbee52942c7?auto=format&fit=crop&w=800&q=80', TRUE, 3),
    ('SEC-FARADAY-BAG', 'RF Shielded Faraday Sleeve', 'Blocks Wi-Fi, Bluetooth, and cellular signals for hardware wallets and lab phones.', 39.00, 40, 'https://images.unsplash.com/photo-1563986768609-322da13575f3?auto=format&fit=crop&w=800&q=80', TRUE, 3),
    ('SWG-HOODIE-OPS', 'GitOps Heavyweight Hoodie', '400gsm organic cotton hoodie with minimalist pipeline graphic.', 68.00, 50, 'https://images.unsplash.com/photo-1556821840-3a63f95609a7?auto=format&fit=crop&w=800&q=80', TRUE, 4),
    ('SWG-THERMOS-01', 'Insulated Terminal Tumbler (500ml)', 'Matte-black double-wall stainless steel tumbler for late-night deployments.', 28.00, 75, 'https://images.unsplash.com/photo-1602143407151-7111542de6e8?auto=format&fit=crop&w=800&q=80', TRUE, 4);
