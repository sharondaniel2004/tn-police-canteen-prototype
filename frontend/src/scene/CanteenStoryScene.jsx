import React, { useMemo, useRef } from 'react';
import { Canvas, useFrame } from '@react-three/fiber';
import { ContactShadows, RoundedBox } from '@react-three/drei';
import * as THREE from 'three';

const clamp01 = (v) => Math.max(0, Math.min(1, v));
const smoothstep = (edge0, edge1, x) => {
  const t = clamp01((x - edge0) / (edge1 - edge0));
  return t * t * (3 - 2 * t);
};

function CanteenDiorama({ progressRef }) {
  const shelfRef = useRef();
  const basketRef = useRef();
  const item1Ref = useRef();
  const item2Ref = useRef();
  const item3Ref = useRef();
  const cardRef = useRef();
  const scanBarRef = useRef();
  const parcelRef = useRef();
  const readyLightRef = useRef();
  const readyRingMatRef = useRef();
  const readyCoreMatRef = useRef();

  const colors = useMemo(
    () => ({
      khaki: new THREE.Color('#B59F6B'),
      readyGreen: new THREE.Color('#2FA66A'),
      tmp: new THREE.Color(),
    }),
    []
  );

  useFrame((state, delta) => {
    const p = clamp01(progressRef.current || 0);
    const dt = Math.min(delta, 0.05);
    const elapsed = state.clock.elapsedTime;

    // Gentle camera glide across the 5 stops
    const targetCamX = THREE.MathUtils.lerp(-1.4, 1.0, p) + Math.sin(elapsed * 0.25) * 0.08;
    const targetCamY = THREE.MathUtils.lerp(2.2, 1.65, smoothstep(0.65, 1.0, p));
    const targetCamZ = THREE.MathUtils.lerp(6.4, 5.2, smoothstep(0.2, 0.9, p));
    state.camera.position.x = THREE.MathUtils.damp(state.camera.position.x, targetCamX, 3.2, dt);
    state.camera.position.y = THREE.MathUtils.damp(state.camera.position.y, targetCamY, 3.2, dt);
    state.camera.position.z = THREE.MathUtils.damp(state.camera.position.z, targetCamZ, 3.2, dt);
    state.camera.lookAt(0, 0.45, 0);

    // Stop 1 -> 2: Shelf gently recedes slightly while basket rises
    const liftT = smoothstep(0.14, 0.36, p);
    const cardT = smoothstep(0.38, 0.56, p);
    const cardExitT = smoothstep(0.60, 0.72, p);
    const packT = smoothstep(0.60, 0.80, p);
    const readyT = smoothstep(0.80, 0.94, p);

    if (shelfRef.current) {
      shelfRef.current.position.x = THREE.MathUtils.lerp(-0.9, -2.1, smoothstep(0.25, 0.75, p));
      shelfRef.current.position.z = THREE.MathUtils.lerp(-0.8, -2.4, smoothstep(0.25, 0.75, p));
      shelfRef.current.rotation.y = THREE.MathUtils.lerp(0.18, 0.42, p);
    }

    // Items arc smoothly from shelf into basket, then hide inside parcel when packed
    const hideInParcel = 1 - smoothstep(0.62, 0.72, p);
    const setItemPose = (ref, start, end, arcHeight, phase) => {
      if (!ref.current) return;
      const t = smoothstep(0.14 + phase, 0.35 + phase, p);
      ref.current.position.x = THREE.MathUtils.lerp(start[0], end[0], t);
      ref.current.position.y = THREE.MathUtils.lerp(start[1], end[1], t) + Math.sin(t * Math.PI) * arcHeight;
      ref.current.position.z = THREE.MathUtils.lerp(start[2], end[2], t);
      ref.current.rotation.y = THREE.MathUtils.lerp(0, 0.25, t) + Math.sin(elapsed * 0.6 + phase * 6) * 0.03;
      ref.current.scale.setScalar(Math.max(0.001, hideInParcel));
    };

    setItemPose(item1Ref, [-1.45, 1.38, -0.7], [-0.36, 0.16, 0.12], 0.95, 0.0);
    setItemPose(item2Ref, [-0.85, 1.48, -0.7], [0.02, 0.22, -0.04], 1.15, 0.04);
    setItemPose(item3Ref, [-0.25, 1.36, -0.7], [0.34, 0.16, 0.16], 0.85, 0.08);

    // Basket appears at Stop 2 and shrinks cleanly as parcel takes over at Stop 4
    if (basketRef.current) {
      const bScale = smoothstep(0.10, 0.22, p) * (1 - smoothstep(0.64, 0.76, p));
      basketRef.current.scale.setScalar(Math.max(0.001, bScale));
      basketRef.current.position.y = THREE.MathUtils.lerp(-0.6, -0.08, liftT);
      basketRef.current.rotation.y = -0.15 + Math.sin(elapsed * 0.4) * 0.04;
    }

    // Stop 3: Smart canteen card slides forward with soft scan light sweep
    if (cardRef.current) {
      const cScale = smoothstep(0.36, 0.45, p) * (1 - cardExitT);
      cardRef.current.scale.setScalar(Math.max(0.001, cScale));
      cardRef.current.position.x = THREE.MathUtils.lerp(2.2, 0.15, cardT) - cardExitT * 1.4;
      cardRef.current.position.y = 0.88 + Math.sin(elapsed * 1.1) * 0.04;
      cardRef.current.position.z = 1.05;
      cardRef.current.rotation.y = THREE.MathUtils.lerp(0.65, -0.12, cardT);
      cardRef.current.rotation.x = -0.12;
    }
    if (scanBarRef.current) {
      scanBarRef.current.position.x = Math.sin(elapsed * 2.8) * 0.62;
    }

    // Stop 4: Basket becomes neatly packed parcel box
    if (parcelRef.current) {
      const pScale = smoothstep(0.62, 0.74, p);
      parcelRef.current.scale.setScalar(Math.max(0.001, pScale));
      parcelRef.current.position.y = THREE.MathUtils.lerp(0.45, 0.02, packT) + Math.sin(elapsed * 0.7) * 0.015 * readyT;
      parcelRef.current.rotation.y = THREE.MathUtils.lerp(-0.5, 0.24, packT);
    }

    // Stop 5: Ready indicator ring & soft accent light turn #2FA66A strictly for Ready
    colors.tmp.copy(colors.khaki).lerp(colors.readyGreen, readyT);
    if (readyRingMatRef.current) {
      readyRingMatRef.current.color.copy(colors.tmp);
      readyRingMatRef.current.emissive.copy(colors.tmp);
      readyRingMatRef.current.emissiveIntensity = THREE.MathUtils.lerp(0.15, 1.35, readyT);
    }
    if (readyCoreMatRef.current) {
      readyCoreMatRef.current.color.copy(colors.tmp);
      readyCoreMatRef.current.emissive.copy(colors.tmp);
      readyCoreMatRef.current.emissiveIntensity = THREE.MathUtils.lerp(0.1, 1.1, readyT);
    }
    if (readyLightRef.current) {
      readyLightRef.current.color.copy(colors.tmp);
      readyLightRef.current.intensity = THREE.MathUtils.lerp(0.4, 3.2, readyT);
    }
  });

  return (
    <>
      <color attach="background" args={['#0E1726']} />
      <fog attach="fog" args={['#0E1726', 8, 17]} />

      {/* One strong warm key light + subtle cool fill */}
      <ambientLight intensity={0.42} color="#E6EAF2" />
      <directionalLight
        position={[4.5, 6.2, 4.2]}
        intensity={2.2}
        color="#FFF5E2"
        castShadow
        shadow-mapSize={[1024, 1024]}
      />
      <directionalLight position={[-4.5, 2.5, -2.5]} intensity={0.55} color="#9BB2D4" />
      <pointLight ref={readyLightRef} position={[0, 1.9, 1.2]} intensity={0.4} distance={6} color="#B59F6B" />

      {/* Subtle counter pedestal */}
      <RoundedBox args={[7.2, 0.16, 4.2]} radius={0.05} smoothness={3} position={[0, -0.58, 0]} receiveShadow>
        <meshStandardMaterial color="#162238" roughness={0.62} metalness={0.18} />
      </RoundedBox>

      {/* Stop 1: Architectural Canteen Shelf */}
      <group ref={shelfRef} position={[-0.9, 0.1, -0.8]}>
        <RoundedBox args={[2.5, 0.09, 0.72]} radius={0.025} position={[0, 0.2, 0]} castShadow receiveShadow>
          <meshStandardMaterial color="#243450" roughness={0.5} metalness={0.2} />
        </RoundedBox>
        <RoundedBox args={[2.5, 0.09, 0.72]} radius={0.025} position={[0, 0.96, 0]} castShadow receiveShadow>
          <meshStandardMaterial color="#243450" roughness={0.5} metalness={0.2} />
        </RoundedBox>
        <RoundedBox args={[2.5, 0.09, 0.72]} radius={0.025} position={[0, 1.72, 0]} castShadow receiveShadow>
          <meshStandardMaterial color="#B59F6B" roughness={0.42} metalness={0.35} />
        </RoundedBox>
        {/* Side uprights */}
        <RoundedBox args={[0.09, 2.25, 0.68]} radius={0.02} position={[-1.22, 0.66, 0]} castShadow>
          <meshStandardMaterial color="#1A2942" roughness={0.45} metalness={0.3} />
        </RoundedBox>
        <RoundedBox args={[0.09, 2.25, 0.68]} radius={0.02} position={[1.22, 0.66, 0]} castShadow>
          <meshStandardMaterial color="#1A2942" roughness={0.45} metalness={0.3} />
        </RoundedBox>
        {/* Decorative background stock items */}
        <RoundedBox args={[0.38, 0.42, 0.34]} radius={0.04} position={[-0.68, 0.46, 0]} castShadow>
          <meshStandardMaterial color="#DFD5BC" roughness={0.68} />
        </RoundedBox>
        <RoundedBox args={[0.3, 0.5, 0.3]} radius={0.05} position={[0.0, 0.5, 0]} castShadow>
          <meshStandardMaterial color="#B59F6B" roughness={0.5} />
        </RoundedBox>
        <RoundedBox args={[0.42, 0.36, 0.34]} radius={0.04} position={[0.68, 0.43, 0]} castShadow>
          <meshStandardMaterial color="#F4F1EA" roughness={0.65} />
        </RoundedBox>
      </group>

      {/* Moving Grocery Items (Stop 1 -> Stop 2) */}
      <group ref={item1Ref}>
        <RoundedBox args={[0.44, 0.52, 0.36]} radius={0.05} castShadow>
          <meshStandardMaterial color="#F4F1EA" roughness={0.62} />
        </RoundedBox>
        <RoundedBox args={[0.45, 0.14, 0.37]} radius={0.02} position={[0, 0.05, 0]}>
          <meshStandardMaterial color="#B59F6B" roughness={0.45} />
        </RoundedBox>
      </group>
      <group ref={item2Ref}>
        <RoundedBox args={[0.34, 0.68, 0.3]} radius={0.06} castShadow>
          <meshStandardMaterial color="#B59F6B" roughness={0.42} metalness={0.12} />
        </RoundedBox>
        <mesh position={[0, 0.38, 0]}>
          <cylinderGeometry args={[0.09, 0.09, 0.09, 24]} />
          <meshStandardMaterial color="#0E1726" roughness={0.35} />
        </mesh>
      </group>
      <group ref={item3Ref}>
        <RoundedBox args={[0.46, 0.38, 0.36]} radius={0.05} castShadow>
          <meshStandardMaterial color="#DFD5BC" roughness={0.66} />
        </RoundedBox>
      </group>

      {/* Stop 2: Minimalist Khaki Basket */}
      <group ref={basketRef} position={[0, -0.08, 0]}>
        <RoundedBox args={[1.5, 0.08, 0.96]} radius={0.03} position={[0, -0.18, 0]} castShadow receiveShadow>
          <meshStandardMaterial color="#B59F6B" roughness={0.45} metalness={0.25} />
        </RoundedBox>
        <RoundedBox args={[1.5, 0.44, 0.06]} radius={0.02} position={[0, 0.04, 0.45]} castShadow>
          <meshStandardMaterial color="#C6B17D" roughness={0.45} metalness={0.2} />
        </RoundedBox>
        <RoundedBox args={[1.5, 0.44, 0.06]} radius={0.02} position={[0, 0.04, -0.45]} castShadow>
          <meshStandardMaterial color="#C6B17D" roughness={0.45} metalness={0.2} />
        </RoundedBox>
        <RoundedBox args={[0.06, 0.44, 0.96]} radius={0.02} position={[-0.72, 0.04, 0]} castShadow>
          <meshStandardMaterial color="#A8915C" roughness={0.45} metalness={0.2} />
        </RoundedBox>
        <RoundedBox args={[0.06, 0.44, 0.96]} radius={0.02} position={[0.72, 0.04, 0]} castShadow>
          <meshStandardMaterial color="#A8915C" roughness={0.45} metalness={0.2} />
        </RoundedBox>
      </group>

      {/* Stop 3: Smart Canteen Card + Soft Scan Light */}
      <group ref={cardRef} position={[0.15, 0.88, 1.05]}>
        <RoundedBox args={[1.65, 1.02, 0.06]} radius={0.05} castShadow>
          <meshStandardMaterial color="#F4F1EA" roughness={0.35} metalness={0.08} />
        </RoundedBox>
        {/* Top navy band */}
        <RoundedBox args={[1.65, 0.22, 0.065]} radius={0.02} position={[0, 0.36, 0]}>
          <meshStandardMaterial color="#0E1726" roughness={0.35} metalness={0.25} />
        </RoundedBox>
        {/* Khaki chip */}
        <RoundedBox args={[0.32, 0.24, 0.072]} radius={0.025} position={[-0.52, 0.04, 0]}>
          <meshStandardMaterial color="#B59F6B" roughness={0.3} metalness={0.65} />
        </RoundedBox>
        {/* Geometric QR stand-in */}
        <RoundedBox args={[0.38, 0.38, 0.072]} radius={0.02} position={[0.48, -0.1, 0]}>
          <meshStandardMaterial color="#1B2942" roughness={0.5} />
        </RoundedBox>
        {/* Soft scanning light bar */}
        <mesh ref={scanBarRef} position={[0, -0.02, 0.06]}>
          <boxGeometry args={[0.06, 0.98, 0.02]} />
          <meshStandardMaterial
            color="#B59F6B"
            emissive="#DFD5BC"
            emissiveIntensity={1.6}
            transparent
            opacity={0.78}
          />
        </mesh>
      </group>

      {/* Stop 4 & 5: Packed Parcel + Ready Indicator */}
      <group ref={parcelRef} position={[0, 0.02, 0]}>
        <RoundedBox args={[1.38, 0.94, 1.02]} radius={0.07} smoothness={4} castShadow receiveShadow>
          <meshStandardMaterial color="#C8B482" roughness={0.72} metalness={0.05} />
        </RoundedBox>
        {/* Neat parcel tape */}
        <RoundedBox args={[1.4, 0.96, 0.18]} radius={0.015} position={[0, 0.0, 0]}>
          <meshStandardMaterial color="#0E1726" roughness={0.5} metalness={0.1} />
        </RoundedBox>
        {/* Pickup tag */}
        <RoundedBox args={[0.42, 0.28, 0.03]} radius={0.02} position={[0.34, 0.22, 0.52]}>
          <meshStandardMaterial color="#F4F1EA" roughness={0.6} />
        </RoundedBox>
        {/* Stop 5 Ready light ring above parcel */}
        <mesh position={[0, 0.92, 0]} rotation={[Math.PI / 2, 0, 0]}>
          <torusGeometry args={[0.48, 0.038, 16, 48]} />
          <meshStandardMaterial ref={readyRingMatRef} color="#B59F6B" emissive="#B59F6B" emissiveIntensity={0.2} />
        </mesh>
        <mesh position={[0, 0.92, 0]}>
          <sphereGeometry args={[0.08, 24, 24]} />
          <meshStandardMaterial ref={readyCoreMatRef} color="#B59F6B" emissive="#B59F6B" emissiveIntensity={0.2} />
        </mesh>
      </group>

      <ContactShadows position={[0, -0.49, 0]} opacity={0.48} scale={9} blur={2.4} far={4} color="#060A12" />
    </>
  );
}

export default function CanteenStoryScene({ progressRef }) {
  return (
    <Canvas
      shadows
      dpr={[1, 1.75]}
      camera={{ position: [-1.4, 2.2, 6.4], fov: 38 }}
      gl={{ antialias: true, powerPreference: 'high-performance' }}
      style={{ width: '100%', height: '100%' }}
    >
      <CanteenDiorama progressRef={progressRef} />
    </Canvas>
  );
}
